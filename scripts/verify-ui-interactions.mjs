import { createRequire } from 'node:module'
import path from 'node:path'

const require = createRequire(import.meta.url)
const { chromium } = require(path.resolve('node_modules/.cache/pw/node_modules/playwright-core'))
const browser = await chromium.launch({
  executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  headless: true,
})
const context = await browser.newContext({ viewport: { width: 390, height: 844 } })
const page = await context.newPage()
const result = (name, value) => console.log(`${name}: ${JSON.stringify(value)}`)

await page.goto('http://localhost:5173/', { waitUntil: 'networkidle' })
result('home', await page.evaluate(() => ({
  overflow: document.documentElement.scrollWidth - innerWidth,
  location: document.querySelector('.home-location')?.innerText,
  buy: document.querySelector('.mini-buy')?.innerText,
})))
await page.locator('.home-location select').nth(1).selectOption('静安区')
await page.waitForTimeout(200)
result('districtCinemaCount', await page.locator('.mini-cinema-row').count())
await page.locator('.mini-cinema-row').first().click()
await page.waitForSelector('.cinema-pick-card')
result('cinemaUrl', page.url())
result('cinemaCards', await page.locator('.cinema-pick-card').count())
await page.locator('.cinema-pick-card').nth(1).click()
await page.waitForTimeout(350)
result('afterCinemaCard', {
  url: page.url(),
  showtimes: await page.locator('.cinema-showtimes').count(),
  scrollY: await page.evaluate(() => window.scrollY),
})
await page.locator('.cinema-sort').click()
result('sortMenu', await page.locator('.cinema-sort-menu button').allTextContents())
await page.locator('.cinema-sort-menu button').nth(1).click()
result('sortLabel', await page.locator('.cinema-sort').innerText())
await page.screenshot({ path: 'artifacts/current-cinema.png', fullPage: true })

await page.goto('http://localhost:5173/movies/1', { waitUntil: 'networkidle' })
result('favoriteLabel', await page.locator('.mini-detail-favorite').getAttribute('aria-label'))
await page.locator('.mini-detail-favorite').click()
await page.waitForTimeout(200)
result('loginDialog', await page.getByRole('dialog', { name: '登录幕间' }).count())
await page.screenshot({ path: 'artifacts/current-movie.png', fullPage: true })

const login = await fetch('http://localhost:8080/api/v1/auth/demo-login', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ phone: '13800000001' }),
}).then((response) => response.json())
await context.addInitScript((session) => {
  localStorage.setItem('curtain_token', session.token)
  localStorage.setItem('curtain_user', JSON.stringify(session.user))
}, login)
await page.goto('http://localhost:5173/movies/1', { waitUntil: 'networkidle' })
await page.locator('.mini-detail-favorite').click()
await page.locator('.mini-detail-favorite.active').waitFor()
result('favoriteAfterAdd', await page.locator('.mini-detail-favorite').getAttribute('aria-label'))
await page.screenshot({ path: 'artifacts/current-movie-favorite.png', fullPage: true })

await page.goto('http://localhost:5173/account', { waitUntil: 'networkidle' })
await page.locator('.account-tabs').waitFor()
await page.getByRole('button', { name: /我的收藏/ }).click()
await page.locator('.favorite-card').first().waitFor()
result('favoritePage', {
  cards: await page.locator('.favorite-card').count(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.screenshot({ path: 'artifacts/current-favorite-page.png', fullPage: true })

const adminLogin = await fetch('http://localhost:8080/api/v1/auth/demo-login', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ phone: '13800000002' }),
}).then((response) => response.json())
await context.addInitScript((session) => {
  localStorage.setItem('curtain_token', session.token)
  localStorage.setItem('curtain_user', JSON.stringify(session.user))
}, adminLogin)
await page.goto('http://localhost:5173/ops?tab=movies', { waitUntil: 'networkidle' })
await page.getByRole('button', { name: /新增影片/ }).click()
await page.waitForTimeout(200)
result('uploadControls', {
  poster: await page.getByRole('button', { name: /选择海报/ }).count(),
  backdrop: await page.getByRole('button', { name: /选择背景图/ }).count(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.screenshot({ path: 'artifacts/current-ops-upload.png', fullPage: true })

await browser.close()
