import { createRequire } from 'node:module'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'

const require = createRequire(import.meta.url)
const { chromium } = require(path.resolve('node_modules/.cache/pw/node_modules/playwright-core'))
const baseUrl = process.env.BASE_URL || 'http://localhost:5173'
const chromePath = process.env.CHROME_PATH || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
const outputDir = path.resolve('artifacts/redesign')

await mkdir(outputDir, { recursive: true })
const browser = await chromium.launch({ executablePath: chromePath, headless: true })

async function shot(name, route, viewport, session) {
  const context = await browser.newContext({ viewport, deviceScaleFactor: 1 })
  if (session?.token) {
    await context.addInitScript((value) => {
      localStorage.setItem('curtain_token', value.token)
      localStorage.setItem('curtain_user', JSON.stringify(value.user))
    }, session)
  }
  const page = await context.newPage()
  await page.goto(baseUrl + route, { waitUntil: 'networkidle' })
  await page.screenshot({ path: path.join(outputDir, `${name}.png`), fullPage: true })
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
  await context.close()
  return overflow
}

const demo = await fetch('http://localhost:8080/api/v1/auth/demo-login', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ phone: '13800000002' }),
}).then((response) => response.json())

const desktop = { width: 1440, height: 900 }
const phone = { width: 390, height: 844 }
const results = []
results.push(['phone-home', await shot('phone-home', '/', phone)])
results.push(['phone-cinemas', await shot('phone-cinemas', '/cinemas', phone)])
results.push(['phone-reviews', await shot('phone-reviews', '/reviews', phone)])
results.push(['phone-account', await shot('phone-account', '/account?tab=tickets', phone, demo)])
results.push(['phone-booking', await shot('phone-booking', '/booking/32', phone, demo)])
results.push(['ops-overview', await shot('ops-overview', '/ops', desktop, demo)])
results.push(['ops-screenings', await shot('ops-screenings', '/ops?tab=screenings', desktop, demo)])
results.push(['ops-orders', await shot('ops-orders', '/ops?tab=orders', desktop, demo)])
results.push(['ops-checkin', await shot('ops-checkin', '/ops?tab=checkin', desktop, demo)])
results.push(['ops-campaigns', await shot('ops-campaigns', '/ops?tab=campaigns', desktop, demo)])
results.push(['ops-phone', await shot('ops-phone', '/ops', phone, demo)])

for (const [name, overflow] of results) {
  console.log(`${name}: overflow=${overflow}`)
}
await browser.close()
