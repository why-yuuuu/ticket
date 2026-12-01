import { createRequire } from 'node:module'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'

const require = createRequire(import.meta.url)
const { chromium } = require(path.resolve('node_modules/.cache/pw/node_modules/playwright-core'))
const baseUrl = process.env.BASE_URL || 'http://localhost:5173'
const apiUrl = process.env.API_URL || 'http://localhost:8080/api/v1'
const chromePath = process.env.CHROME_PATH || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
const outputDir = path.resolve('artifacts/redesign')

await mkdir(outputDir, { recursive: true })
const browser = await chromium.launch({ executablePath: chromePath, headless: true })

async function shot(name, route, viewport, session, options = {}) {
  const context = await browser.newContext({ viewport, deviceScaleFactor: 1 })
  if (session?.token) {
    await context.addInitScript((value) => {
      localStorage.setItem('curtain_token', value.token)
      localStorage.setItem('curtain_user', JSON.stringify(value.user))
    }, session)
  }
  const page = await context.newPage()
  await page.goto(baseUrl + route, { waitUntil: 'domcontentloaded' })
  await page.waitForTimeout(450)
  if (options.openLogin) {
    await page.getByRole('button', { name: /登录/ }).first().click()
    await page.getByRole('dialog', { name: '登录幕间' }).waitFor()
    await page.waitForTimeout(250)
  }
  await page.screenshot({
    path: path.join(outputDir, `${name}.png`),
    fullPage: viewport.width > 680,
  })
  await page.evaluate(() => window.scrollTo(0, document.documentElement.scrollHeight))
  await page.waitForTimeout(100)
  const metrics = await page.evaluate(() => {
    const fixedNav = ['.bottom-nav', '.ops-mobile-tabs']
      .map((selector) => document.querySelector(selector))
      .find((element) => element && getComputedStyle(element).display !== 'none')
    const rect = fixedNav?.getBoundingClientRect()
    const content = document.querySelector('.mini-main, .ops-content')
    const contentRect = content?.getBoundingClientRect()
    const contentChildren = content ? Array.from(content.children) : []
    const contentBottom = contentChildren.length
      ? Math.max(
          ...contentChildren.map(
            (element) => element.getBoundingClientRect().bottom + window.scrollY,
          ),
        )
      : contentRect
        ? contentRect.bottom + window.scrollY
        : document.documentElement.scrollHeight
    return {
      overflow: document.documentElement.scrollWidth - window.innerWidth,
      fixedNavBottom: rect ? Math.round(window.innerHeight - rect.bottom) : null,
      navContentGap: rect ? Math.round(rect.top + window.scrollY - contentBottom) : null,
      scrollY: window.scrollY,
    }
  })
  await context.close()
  return metrics
}

async function demoLogin(phone) {
  const response = await fetch(`${apiUrl}/auth/demo-login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ phone }),
  })
  if (!response.ok) {
    throw new Error(`Demo login failed for ${phone}: ${response.status} ${await response.text()}`)
  }
  return response.json()
}

async function api(path, token, options = {}) {
  const response = await fetch(`${apiUrl}${path}`, {
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(options.headers ?? {}),
    },
  })
  if (!response.ok) {
    throw new Error(`${path} failed: ${response.status} ${await response.text()}`)
  }
  return response.status === 204 ? null : response.json()
}

const userSession = await demoLogin('13800000001')
const adminSession = await demoLogin('13800000002')
const tomorrow = new Date(Date.now() + 86400000)
const tomorrowValue = [
  tomorrow.getFullYear(),
  String(tomorrow.getMonth() + 1).padStart(2, '0'),
  String(tomorrow.getDate()).padStart(2, '0'),
].join('-')
const screenings = await fetch(`${apiUrl}/screenings?date=${tomorrowValue}`, {
  headers: { Authorization: `Bearer ${userSession.token}` },
}).then(async (response) => {
  if (!response.ok) {
    throw new Error(`Screening lookup failed: ${response.status} ${await response.text()}`)
  }
  return response.json()
})
const screeningId = screenings[0]?.id
if (!screeningId) {
  throw new Error(`No screenings available on ${tomorrowValue}`)
}
const seatMap = await api(`/screenings/${screeningId}/seats`, userSession.token)
const availableSeatIds = seatMap.seats
  .filter((seat) => seat.status === 'AVAILABLE')
  .slice(0, 2)
  .map((seat) => seat.id)
if (availableSeatIds.length !== 2) {
  throw new Error(`Not enough available seats for ${screeningId}`)
}
const hold = await api(`/screenings/${screeningId}/seat-holds`, userSession.token, {
  method: 'POST',
  body: JSON.stringify({
    seatIds: availableSeatIds,
    clientRequestId: crypto.randomUUID(),
  }),
})
const paymentOrder = await api('/orders', userSession.token, {
  method: 'POST',
  body: JSON.stringify({
    holdToken: hold.holdToken,
    contactName: userSession.user.nickname,
    contactPhone: userSession.user.phone,
    idempotencyKey: crypto.randomUUID(),
  }),
})
const paymentOffers = await api(
  `/coupons/available?cinemaId=${screenings[0].cinemaId}`,
  userSession.token,
)
const paymentCoupon = paymentOffers.find(
  (coupon) => coupon.status === 'AVAILABLE' && coupon.minSpend <= paymentOrder.originalAmount,
)
if (paymentCoupon) {
  await api(`/orders/${paymentOrder.orderNo}/coupon`, userSession.token, {
    method: 'POST',
    body: JSON.stringify({ couponClaimId: paymentCoupon.claimId }),
  })
}

const desktop = { width: 1440, height: 900 }
const phone = { width: 390, height: 844 }
const results = []
results.push(['phone-home', await shot('phone-home', '/', phone)])
results.push(['phone-cinemas', await shot('phone-cinemas', '/cinemas', phone)])
results.push(['phone-movie-reviews', await shot('phone-movie-reviews', '/movies/1?tab=reviews', phone, null)])
results.push(['phone-coupons', await shot('phone-coupons', '/coupons', phone, userSession)])
results.push(['phone-account', await shot('phone-account', '/account?tab=tickets', phone, userSession)])
results.push(['phone-booking', await shot('phone-booking', `/booking/${screeningId}`, phone, userSession)])
results.push(['phone-payment', await shot('phone-payment', `/pay/${paymentOrder.orderNo}`, phone, userSession)])
results.push(['phone-movie-schedule', await shot('phone-movie-schedule', '/movies/1', phone, userSession)])
results.push(['phone-login', await shot('phone-login', '/', phone, null, { openLogin: true })])
results.push(['ops-account-redirect', await shot('ops-account-redirect', '/account', phone, adminSession)])
results.push(['ops-overview', await shot('ops-overview', '/ops', desktop, adminSession)])
results.push(['ops-screenings', await shot('ops-screenings', '/ops?tab=screenings', desktop, adminSession)])
results.push(['ops-movies', await shot('ops-movies', '/ops?tab=movies', desktop, adminSession)])
results.push(['ops-halls', await shot('ops-halls', '/ops?tab=halls', desktop, adminSession)])
results.push(['ops-orders', await shot('ops-orders', '/ops?tab=orders', desktop, adminSession)])
results.push(['ops-checkin', await shot('ops-checkin', '/ops?tab=checkin', desktop, adminSession)])
results.push(['ops-campaigns', await shot('ops-campaigns', '/ops?tab=campaigns', desktop, adminSession)])
results.push(['ops-reviews', await shot('ops-reviews', '/ops?tab=reviews', desktop, adminSession)])
results.push(['ops-analytics', await shot('ops-analytics', '/ops?tab=analytics', desktop, adminSession)])
results.push(['ops-phone', await shot('ops-phone', '/ops', phone, adminSession)])
results.push(['ops-phone-screenings', await shot('ops-phone-screenings', '/ops?tab=screenings', phone, adminSession)])
results.push(['ops-phone-movies', await shot('ops-phone-movies', '/ops?tab=movies', phone, adminSession)])
results.push(['ops-phone-orders', await shot('ops-phone-orders', '/ops?tab=orders', phone, adminSession)])
results.push(['ops-phone-checkin', await shot('ops-phone-checkin', '/ops?tab=checkin', phone, adminSession)])
results.push(['ops-phone-campaigns', await shot('ops-phone-campaigns', '/ops?tab=campaigns', phone, adminSession)])

for (const [name, metrics] of results) {
  console.log(
    `${name}: overflow=${metrics.overflow}, fixedNavBottom=${metrics.fixedNavBottom}, `
      + `navContentGap=${metrics.navContentGap}`,
  )
  if (metrics.overflow > 1) {
    throw new Error(`${name} has ${metrics.overflow}px horizontal overflow`)
  }
  if (metrics.fixedNavBottom !== null && Math.abs(metrics.fixedNavBottom) > 1) {
    throw new Error(`${name} bottom navigation is not attached to the viewport`)
  }
  if (metrics.navContentGap !== null && metrics.navContentGap < 0) {
    throw new Error(`${name} fixed navigation overlaps page content by ${-metrics.navContentGap}px`)
  }
}
await browser.close()
