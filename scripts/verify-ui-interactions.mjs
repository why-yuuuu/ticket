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

await page.goto('http://localhost:5173/', { waitUntil: 'domcontentloaded' })
await page.locator('.mini-movie-card').first().waitFor()
result('home', await page.evaluate(() => ({
  overflow: document.documentElement.scrollWidth - innerWidth,
  location: document.querySelector('.home-location')?.innerText,
  buy: document.querySelector('.mini-buy')?.innerText,
  buyHeight: Math.round(document.querySelector('.mini-buy')?.getBoundingClientRect().height ?? 0),
  bottomNav: Array.from(document.querySelectorAll('.bottom-nav a')).map((item) => item.textContent?.trim()),
})))
await page.locator('.home-location-trigger').click()
await page.getByRole('dialog', { name: '选择观影地区' }).waitFor()
result('locationPicker', {
  heading: await page.locator('.location-modal-head h2').innerText(),
  provinces: await page.locator('.location-option[data-level="province"]').count(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.locator('.location-option[data-code="310000"]').click()
await page.getByRole('heading', { name: '选择区县' }).waitFor()
await page.locator('.location-option[data-code="310106"]').click()
await page.getByRole('dialog', { name: '选择观影地区' }).waitFor({ state: 'detached' })
await page.waitForTimeout(200)
result('districtCinemaCount', {
  count: await page.locator('.mini-cinema-row').count(),
  location: await page.locator('.home-location-trigger').innerText(),
})
await page.locator('.home-location-trigger').click()
await page.getByRole('dialog', { name: '选择观影地区' }).waitFor()
await page.locator('.location-option[data-code="310000"]').click()
await page.locator('.location-breadcrumb button').first().click()
await page.locator('.location-option[data-code="440000"]').click()
await page.locator('.location-option[data-code="440300"]').click()
await page.getByRole('heading', { name: '选择区县' }).waitFor()
await page.locator('.location-option[data-code="all"]').click()
await page.waitForTimeout(250)
result('otherCityEmptyState', {
  rows: await page.locator('.mini-cinema-row').count(),
  empty: await page.locator('.mini-empty').innerText(),
  location: await page.locator('.home-location-trigger').innerText(),
})
await page.goto('http://localhost:5173/movies/1', { waitUntil: 'domcontentloaded' })
await page.locator('.mini-schedule-section').waitFor()
result('otherCityMovieEmptyState', {
  location: await page.locator('.schedule-location').innerText(),
  cinemas: await page.locator('.mini-schedule-filter button').count() - 2,
  empty: await page.locator('.empty-panel').innerText(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.goto('http://localhost:5173/', { waitUntil: 'domcontentloaded' })
await page.locator('.home-location-trigger').waitFor()
await page.locator('.home-location-trigger').click()
await page.getByRole('dialog', { name: '选择观影地区' }).waitFor()
await page.locator('.location-breadcrumb button').first().click()
await page.locator('.location-option[data-code="310000"]').click()
await page.locator('.location-option[data-code="310106"]').click()
await page.waitForTimeout(200)
await page.goto('http://localhost:5173/movies/1', { waitUntil: 'domcontentloaded' })
await page.locator('.mini-schedule-section').waitFor()
result('movieDistrictCinemas', {
  location: await page.locator('.schedule-location').innerText(),
  cinemaFilters: await page.locator('.mini-schedule-filter button').allTextContents(),
  groups: await page.locator('.mini-schedule-cinema').allTextContents(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.goto('http://localhost:5173/', { waitUntil: 'domcontentloaded' })
await page.locator('.mini-cinema-row').first().waitFor()
await page.locator('.mini-cinema-row').first().click()
await page.waitForSelector('.cinema-pick-card')
result('cinemaUrl', page.url())
result('cinemaCards', await page.locator('.cinema-pick-card').count())
await page.locator('.cinema-pick-card').first().click()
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
await page.locator('.cinema-page .mini-city').click()
await page.getByRole('dialog', { name: '选择观影地区' }).waitFor()
result('cinemaLocationPicker', {
  breadcrumb: await page.locator('.location-breadcrumb').innerText(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.getByRole('button', { name: '关闭地区选择' }).click()
await page.screenshot({ path: 'artifacts/current-cinema.png', fullPage: true })

await page.goto('http://localhost:5173/movies/1', { waitUntil: 'domcontentloaded' })
await page.locator('.mini-detail-favorite').waitFor()
result('favoriteLabel', await page.locator('.mini-detail-favorite').getAttribute('aria-label'))
await page.locator('.mini-detail-favorite').click()
await page.waitForTimeout(200)
result('loginDialog', await page.getByRole('dialog', { name: '登录幕间' }).count())
result('loginCapabilities', {
  demoButtons: await page.locator('.demo-account').count(),
  demoStatus: await page.locator('.demo-status').count(),
})
await page.screenshot({ path: 'artifacts/current-movie.png', fullPage: true })

await page.goto('http://localhost:5173/ops?tab=overview', { waitUntil: 'domcontentloaded' })
await page.waitForURL('http://localhost:5173/')
result('guestOpsGuard', {
  url: page.url(),
  opsShell: await page.locator('.ops-shell').count(),
})

const login = await fetch('http://localhost:8080/api/v1/auth/demo-login', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ phone: '13800000001' }),
}).then((response) => response.json())
await page.goto('http://localhost:5173/', { waitUntil: 'domcontentloaded' })
await page.locator('.home-location-trigger').click()
await page.getByRole('dialog', { name: '选择观影地区' }).waitFor()
await page.locator('.location-breadcrumb button').first().click()
await page.locator('.location-option[data-code="310000"]').click()
await page.getByRole('heading', { name: '选择区县' }).waitFor()
await page.locator('.location-option[data-code="all"]').click()
await page.getByRole('dialog', { name: '选择观影地区' }).waitFor({ state: 'detached' })
await context.addInitScript((session) => {
  localStorage.setItem('curtain_token', session.token)
  localStorage.setItem('curtain_user', JSON.stringify(session.user))
}, login)
await page.goto('http://localhost:5173/movies/1', { waitUntil: 'domcontentloaded' })
await page.locator('.mini-detail-favorite').waitFor()
await page.locator('.mini-detail-favorite').click()
await page.waitForFunction(() =>
  document.querySelector('.mini-detail-favorite')?.getAttribute('aria-label') === '取消收藏',
)
result('favoriteAfterAdd', await page.locator('.mini-detail-favorite').getAttribute('aria-label'))
await page.screenshot({ path: 'artifacts/current-movie-favorite.png', fullPage: true })

await page.goto('http://localhost:5173/ops?tab=overview', { waitUntil: 'domcontentloaded' })
await page.waitForURL('http://localhost:5173/')
result('userOpsGuard', {
  url: page.url(),
  opsShell: await page.locator('.ops-shell').count(),
})

await page.goto('http://localhost:5173/movies/1', { waitUntil: 'domcontentloaded' })
await page.locator('.mini-showtime-row').first().click()
await page.locator('.seat').first().waitFor()
result('bookingSeatMap', {
  seats: await page.locator('.seat').count(),
  rows: await page.locator('.seat-row').count(),
  seatMapHeight: Math.round(
    (await page.locator('.seat-map-wrap').boundingBox())?.height ?? 0,
  ),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.locator('.seat').nth(10).click()
result('bookingSeatSelection', {
  selected: await page.locator('.seat.selected').count(),
})
await page.screenshot({ path: 'artifacts/current-booking.png', fullPage: true })

await page.goto('http://localhost:5173/movies/2?tab=reviews', { waitUntil: 'domcontentloaded' })
await page.locator('.movie-review-item').first().waitFor()
result('movieReviews', {
  heading: await page.locator('.movie-review-head h2').innerText(),
  reviewCount: await page.locator('.movie-review-item').count(),
  reviewText: await page.locator('.movie-review-item > p').first().innerText(),
  inlineUrl: page.url(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.screenshot({ path: 'artifacts/current-movie-reviews.png', fullPage: true })

await page.goto('http://localhost:5173/reviews?movieId=2', { waitUntil: 'domcontentloaded' })
await page.waitForURL('**/movies/2?tab=reviews')
await page.locator('.movie-review-section').waitFor()
result('legacyReviewRedirect', {
  url: page.url(),
  inlineReviews: await page.locator('.movie-review-section').count(),
})

await page.goto('http://localhost:5173/coupons', { waitUntil: 'domcontentloaded' })
await page.locator('.coupon-view').waitFor()
await page.locator('.coupon-ticket').first().waitFor()
result('couponPage', {
  cards: await page.locator('.coupon-ticket').count(),
  bottomNav: await page.locator('.bottom-nav a').nth(2).innerText(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.screenshot({ path: 'artifacts/current-coupons.png', fullPage: true })

await page.goto('http://localhost:5173/account', { waitUntil: 'domcontentloaded' })
await page.locator('.account-tabs').waitFor()
await page.getByRole('button', { name: /我的收藏/ }).click()
await page.locator('.favorite-card').first().waitFor()
result('favoritePage', {
  cards: await page.locator('.favorite-card').count(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.screenshot({ path: 'artifacts/current-favorite-page.png', fullPage: true })

await page.locator('.mini-avatar').click()
await page.locator('.account-popover').waitFor()
result('accountMenu', {
  items: await page.locator('.account-popover > button').allTextContents(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.screenshot({ path: 'artifacts/current-account-menu.png', fullPage: true })
await page.getByRole('button', { name: /账号信息/ }).click()
await page.getByRole('dialog', { name: '账号信息' }).waitFor()
result('accountInfo', await page.locator('.account-info-modal').innerText())
await page.screenshot({ path: 'artifacts/current-account-info.png', fullPage: true })
await page.getByRole('button', { name: '完成' }).click()

const adminLogin = await fetch('http://localhost:8080/api/v1/auth/demo-login', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ phone: '13800000002' }),
}).then((response) => response.json())
await context.addInitScript((session) => {
  localStorage.setItem('curtain_token', session.token)
  localStorage.setItem('curtain_user', JSON.stringify(session.user))
}, adminLogin)
await page.goto('http://localhost:5173/account', { waitUntil: 'domcontentloaded' })
await page.waitForURL('**/ops')
result('adminAccountRedirect', {
  url: page.url(),
  opsEntry: await page.locator('.ops-entry').count(),
  backToUser: await page.locator('.ops-back-link').count(),
})
await page.goto('http://localhost:5173/booking/20', { waitUntil: 'domcontentloaded' })
await page.waitForURL('**/ops')
result('adminBookingGuard', {
  url: page.url(),
})
await page.goto('http://localhost:5173/ops?tab=movies', { waitUntil: 'domcontentloaded' })
await page.getByRole('button', { name: /新增影片/ }).waitFor()
await page.getByRole('button', { name: /新增影片/ }).click()
await page.waitForTimeout(200)
result('uploadControls', {
  poster: await page.getByRole('button', { name: /选择海报/ }).count(),
  backdrop: await page.getByRole('button', { name: /选择背景图/ }).count(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.screenshot({ path: 'artifacts/current-ops-upload.png', fullPage: true })
const mobileModalMetrics = []
for (const viewport of [
  { width: 390, height: 844 },
  { width: 559, height: 788 },
]) {
  await page.setViewportSize(viewport)
  const modal = page.locator('.ops-modal-wide')
  await modal.waitFor()
  const saveButton = modal.getByRole('button', { name: '保存影片' })
  await saveButton.scrollIntoViewIfNeeded()
  mobileModalMetrics.push(await page.evaluate(() => {
    const modalElement = document.querySelector('.ops-modal-wide')
    const actionsElement = document.querySelector('.ops-modal-actions')
    const saveElement = Array.from(document.querySelectorAll('.ops-modal-wide button'))
      .find((button) => button.textContent?.trim() === '保存影片')
    const modalRect = modalElement?.getBoundingClientRect()
    const saveRect = saveElement?.getBoundingClientRect()
    return {
      viewport: `${innerWidth}x${innerHeight}`,
      modalHeight: Math.round(modalRect?.height ?? 0),
      modalScrollable: (modalElement?.scrollHeight ?? 0) > (modalElement?.clientHeight ?? 0),
      saveVisible: Boolean(saveRect && saveRect.top >= 0 && saveRect.bottom <= innerHeight),
      actionsVisible: Boolean(actionsElement && actionsElement.getBoundingClientRect().bottom <= innerHeight),
      overflow: document.documentElement.scrollWidth - innerWidth,
    }
  }))
}
result('opsModalMobile', mobileModalMetrics)
await page.screenshot({ path: 'artifacts/current-ops-movie-modal-mobile.png', fullPage: true })
await page.locator('.ops-modal-wide button[type="button"]').first().click()

await page.setViewportSize({ width: 390, height: 844 })
await page.locator('.ops-account').click()
await page.locator('.ops-account-popover').waitFor()
result('opsAccountMenu', {
  items: await page.locator('.ops-account-popover > button').allTextContents(),
  expanded: await page.locator('.ops-account').getAttribute('aria-expanded'),
  topmost: await page.evaluate(() => {
    const head = document.querySelector('.account-popover-head')
    const rect = head?.getBoundingClientRect()
    if (!rect) return false
    const topElement = document.elementFromPoint(rect.left + rect.width / 2, rect.top + 4)
    return Boolean(topElement && head?.contains(topElement))
  }),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.screenshot({ path: 'artifacts/current-ops-account-menu.png', fullPage: true })
await page.getByRole('button', { name: /账号信息/ }).click()
await page.getByRole('dialog', { name: '账号信息' }).waitFor()
result('opsAccountInfo', {
  role: await page.locator('.account-info-modal dd').last().innerText(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.getByRole('button', { name: '完成' }).click()

await page.goto('http://localhost:5173/ops?tab=screenings', { waitUntil: 'domcontentloaded' })
await page.locator('.screening-manage-row').first().waitFor()
await page.getByRole('button', { name: '查看场次座位图' }).first().click()
await page.locator('.screening-seat-grid').waitFor()
result('opsSeatMap', {
  seats: await page.locator('.ops-seat-cell').count(),
  legend: await page.locator('.screening-seat-legend').innerText(),
  overflow: await page.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await page.screenshot({ path: 'artifacts/current-ops-seat-map.png', fullPage: true })
await page.getByRole('button', { name: '关闭' }).click()

const guestContext = await browser.newContext({ viewport: { width: 390, height: 844 } })
const loginModalSession = await guestContext.newPage()
await loginModalSession.goto('http://localhost:5173/', { waitUntil: 'domcontentloaded' })
await loginModalSession.locator('.mini-movie-card').first().waitFor()
await loginModalSession.getByRole('button', { name: /^登录$/ }).click()
await loginModalSession.getByRole('button', { name: '还没有账号？立即注册' }).click()
await loginModalSession.getByRole('button', { name: '影院商家' }).click()
await loginModalSession.locator('.login-form select').waitFor()
result('merchantRegistration', {
  options: await loginModalSession.locator('.login-form select option').count(),
  selectedCinema: await loginModalSession.locator('.login-form select').inputValue(),
  loginButtons: await loginModalSession.locator('.demo-account').count(),
  overflow: await loginModalSession.evaluate(() => document.documentElement.scrollWidth - innerWidth),
})
await loginModalSession.screenshot({ path: 'artifacts/current-merchant-register.png' })
await guestContext.close()

await browser.close()
