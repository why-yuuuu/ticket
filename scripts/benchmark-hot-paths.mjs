// Reproducible local benchmark for the seat-map read path and coupon claim path.
// Prerequisite: backend and MySQL/Redis are running; backend started with -Demo.
//   node scripts/benchmark-hot-paths.mjs

import { writeFile, mkdir } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

const baseUrl = (process.env.API_BASE_URL || 'http://localhost:8080/api/v1').replace(/\/$/, '')
const cinemaId = Number(process.env.CINEMA_ID || 1)
const readRequests = Number(process.env.READ_REQUESTS || 300)
const readConcurrency = Number(process.env.READ_CONCURRENCY || 20)
const claimStock = Number(process.env.CLAIM_STOCK || 100)
const claimRequests = Number(process.env.CLAIM_REQUESTS || 260)
const rounds = Number(process.env.BENCH_ROUNDS || 3)
const outputDir = path.resolve('artifacts/benchmarks')

function assert(condition, message) {
  if (!condition) throw new Error(message)
}

async function request(url, options = {}) {
  const response = await fetch(url, {
    method: options.method || 'GET',
    headers: {
      'Content-Type': 'application/json',
      ...(options.token ? { Authorization: `Bearer ${options.token}` } : {}),
    },
    body: options.body ? JSON.stringify(options.body) : undefined,
  })
  const text = await response.text()
  return { status: response.status, body: text ? JSON.parse(text) : null }
}

function percentile(sorted, value) {
  if (!sorted.length) return null
  const index = Math.min(sorted.length - 1, Math.ceil(sorted.length * value) - 1)
  return sorted[Math.max(0, index)]
}

async function runPool(items, concurrency, worker) {
  let next = 0
  async function consume() {
    while (next < items.length) {
      const index = next++
      await worker(items[index], index)
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, items.length) }, consume))
}

function localDateTime(offsetMs) {
  const date = new Date(Date.now() + offsetMs)
  const pad = (value) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
    + `T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

let phoneSequence = Number(String(Date.now()).slice(-8)) * 10

function nextPhone() {
  phoneSequence = (phoneSequence + 1) % 1_000_000_000
  return '13' + String(phoneSequence).padStart(9, '0')
}

async function demoLogin(phone) {
  const response = await request(`${baseUrl}/auth/demo-login`, {
    method: 'POST',
    body: { phone },
  })
  assert(response.status === 200, `Demo login failed: ${response.status} ${JSON.stringify(response.body)}`)
  return response.body.token
}

async function register() {
  let response
  for (let attempt = 0; attempt < 3; attempt++) {
    response = await request(`${baseUrl}/auth/register`, {
      method: 'POST',
      body: {
        phone: nextPhone(),
        password: `Bench-${crypto.randomUUID()}`,
        nickname: '基准测试账号',
      },
    })
    if (response.status !== 409 || response.body?.code !== 'PHONE_ALREADY_EXISTS') break
  }
  assert(response.status === 200, `Registration failed: ${response.status} ${JSON.stringify(response.body)}`)
  return response.body.token
}

await mkdir(outputDir, { recursive: true })
const userToken = await demoLogin('13800000001')
const adminToken = await demoLogin('13800000002')

const tomorrow = new Date(Date.now() + 86400000)
const date = [
  tomorrow.getFullYear(),
  String(tomorrow.getMonth() + 1).padStart(2, '0'),
  String(tomorrow.getDate()).padStart(2, '0'),
].join('-')
const screenings = await request(`${baseUrl}/screenings?cinemaId=${cinemaId}&date=${date}`, {
  token: userToken,
})
assert(screenings.status === 200 && screenings.body.length, 'No screening available for benchmark.')
const screeningId = screenings.body[0].id
const seatMapUrl = `${baseUrl}/screenings/${screeningId}/seats`

for (let i = 0; i < 20; i++) await request(seatMapUrl)

const suffix = Date.now().toString(36)
const allRounds = []
for (let round = 0; round < rounds; round++) {
  const readLatencies = []
  const readStarted = performance.now()
  await runPool(Array.from({ length: readRequests }), readConcurrency, async () => {
    const started = performance.now()
    const response = await request(seatMapUrl)
    readLatencies.push(performance.now() - started)
    assert(response.status === 200, `Seat-map request failed: ${response.status}`)
  })
  const readWindowMs = performance.now() - readStarted
  readLatencies.sort((a, b) => a - b)

  const created = await request(`${baseUrl}/admin/cinemas/${cinemaId}/coupons`, {
    method: 'POST',
    token: adminToken,
    body: {
      name: `基准券-${suffix}-${round + 1}`,
      discountAmount: 500,
      minSpend: 1000,
      totalStock: claimStock,
      startsAt: localDateTime(-60_000),
      endsAt: localDateTime(24 * 60 * 60 * 1000),
    },
  })
  assert(created.status === 200, `Coupon creation failed: ${created.status} ${JSON.stringify(created.body)}`)

  const tokens = await Promise.all(Array.from({ length: claimRequests }, register))
  const claimStatuses = []
  const claimStarted = performance.now()
  await runPool(tokens, 40, async (token) => {
    const response = await request(`${baseUrl}/coupons/${created.body.id}/claims`, {
      method: 'POST',
      token,
    })
    claimStatuses.push({ status: response.status, code: response.body?.code })
  })
  const claimWindowMs = performance.now() - claimStarted

  const successes = claimStatuses.filter((item) => item.status === 200).length
  const soldOut = claimStatuses.filter(
    (item) => item.status === 409 && item.code === 'COUPON_SOLD_OUT',
  ).length
  assert(successes === claimStock, `Expected ${claimStock} successful claims, received ${successes}.`)
  assert(soldOut === claimRequests - claimStock, `Expected ${claimRequests - claimStock} sold-out responses, received ${soldOut}.`)

  const templates = await request(`${baseUrl}/admin/cinemas/${cinemaId}/coupons`, { token: adminToken })
  const template = templates.body.find((item) => item.id === created.body.id)
  assert(template?.remainingStock === 0, `Remaining stock is ${template?.remainingStock}, expected 0.`)

  allRounds.push({
    seatMapRead: {
      throughputRequestsPerSecond: readRequests / (readWindowMs / 1000),
      p50Ms: percentile(readLatencies, 0.50),
      p95Ms: percentile(readLatencies, 0.95),
      maxMs: readLatencies.at(-1),
    },
    couponClaim: {
      throughputRequestsPerSecond: claimRequests / (claimWindowMs / 1000),
      successes,
      soldOutResponses: soldOut,
      remainingStock: template.remainingStock,
    },
  })
}

const median = (values) => {
  const ordered = [...values].sort((a, b) => a - b)
  return ordered[Math.floor(ordered.length / 2)]
}
const report = {
  generatedAt: new Date().toISOString(),
  environment: {
    os: `${os.platform()} ${os.release()}`,
    cpu: os.cpus()[0]?.model?.trim(),
    logicalCores: os.cpus().length,
    totalMemoryGiB: Number((os.totalmem() / 1024 ** 3).toFixed(1)),
    node: process.version,
    backend: 'Spring Boot 3.5.7 / Java 22 runtime / HikariCP pool=12',
    storage: 'MySQL 8.4 and Redis 6.2.6 in local Docker',
    network: 'localhost loopback, no TLS',
  },
  rounds: allRounds.length,
  seatMapRead: {
    requestsPerRound: readRequests,
    concurrency: readConcurrency,
    runs: allRounds.length,
    throughputRequestsPerSecond: Number(median(
      allRounds.map((item) => item.seatMapRead.throughputRequestsPerSecond),
    ).toFixed(1)),
    p50Ms: Number(median(allRounds.map((item) => item.seatMapRead.p50Ms)).toFixed(1)),
    p95Ms: Number(median(allRounds.map((item) => item.seatMapRead.p95Ms)).toFixed(1)),
    maxMs: Number(median(allRounds.map((item) => item.seatMapRead.maxMs)).toFixed(1)),
  },
  couponClaim: {
    requestsPerRound: claimRequests,
    concurrency: 40,
    stockPerRound: claimStock,
    runs: allRounds.length,
    throughputRequestsPerSecond: Number(median(
      allRounds.map((item) => item.couponClaim.throughputRequestsPerSecond),
    ).toFixed(1)),
    successesPerRound: claimStock,
    soldOutResponsesPerRound: claimRequests - claimStock,
    remainingStock: 0,
  },
}

await writeFile(path.join(outputDir, 'latest.json'), JSON.stringify(report, null, 2))
console.log(JSON.stringify(report, null, 2))
