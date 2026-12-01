import { createRequire } from 'node:module';
import { mkdir } from 'node:fs/promises';
import path from 'node:path';

const require = createRequire(import.meta.url);
const { chromium } = require(path.resolve('node_modules/.cache/pw/node_modules/playwright-core'));

const baseUrl = process.env.BASE_URL || 'http://localhost:5173';
const chromePath = process.env.CHROME_PATH
  || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
const outputDir = path.resolve('artifacts/responsive');
const token = process.env.AUDIT_TOKEN;
const user = process.env.AUDIT_USER;
const routes = [
  '/',
  '/movies/2?tab=reviews',
  '/account?tab=coupons',
  '/movies/1',
  '/booking/32',
  '/ops',
];
const viewports = [
  { name: 'phone', width: 390, height: 844 },
  { name: 'desktop', width: 1440, height: 900 },
];

await mkdir(outputDir, { recursive: true });
const browser = await chromium.launch({ executablePath: chromePath, headless: true });
const failures = [];

for (const viewport of viewports) {
  const context = await browser.newContext({
    viewport: { width: viewport.width, height: viewport.height },
    deviceScaleFactor: 1,
  });
  if (token) {
    await context.addInitScript((value) => {
      localStorage.setItem('curtain_token', value.token);
      localStorage.setItem('curtain_user', value.user);
    }, { token, user: user || '' });
  }
  const page = await context.newPage();
  for (const route of routes) {
    const url = baseUrl + route;
    await page.goto(url, { waitUntil: 'networkidle' });
    await page.waitForTimeout(450);
    const result = await page.evaluate(() => {
      const root = document.documentElement;
      const offenders = [...document.querySelectorAll('body *')]
        .filter((element) => {
          const style = getComputedStyle(element);
          const rect = element.getBoundingClientRect();
          return style.position !== 'fixed'
            && rect.width > 0
            && rect.right > innerWidth + 1;
        })
        .slice(0, 8)
        .map((element) => ({
          tag: element.tagName.toLowerCase(),
          className: String(element.className || '').slice(0, 80),
          right: Math.round(element.getBoundingClientRect().right),
        }));
      return {
        innerWidth,
        scrollWidth: root.scrollWidth,
        path: location.pathname + location.search,
        offenders,
      };
    });
    const slug = route === '/' ? 'home' : route.replace(/[/?=&]/g, '-').replace(/^-+|-+$/g, '');
    await page.screenshot({
      path: path.join(outputDir, `${viewport.name}-${slug}.png`),
      fullPage: true,
    });
    if (result.scrollWidth > viewport.width + 1) {
      failures.push({ viewport: viewport.name, route, ...result });
    }
    console.log(JSON.stringify({ viewport: viewport.name, route, ...result }));
  }
  await context.close();
}

await browser.close();
if (failures.length) {
  console.error(JSON.stringify({ failures }, null, 2));
  process.exitCode = 1;
}
