import { mkdir, writeFile } from 'node:fs/promises'
import { PNG } from 'pngjs'
import pixelmatch from 'pixelmatch'
import assert from 'node:assert/strict'
import { serve, testPage, launch, signIn } from './browser.mjs'

// Each selector waits for real content, not just the page or a loading skeleton.
const routes = [
  ['login/index', '.auth-page .submit-btn'], ['workbench/index', '.workbench .task-card'],
  ['task/list', '.task-list .task-card'], ['task/detail?id=1', '.detail-page .review-item'],
  ['task/edit?id=1', '.edit-page .save-button'], ['schedule/index', '.day-agenda .task-card'],
  ['notification/list', '.notifications .notice'], ['review/list', '.reviews .item'],
  ['review/edit?id=3', '.editor textarea'], ['review/detail?id=3', '.detail .section'],
  ['statistics/index', '.statistics-page .review-row'], ['user/index', '.profile-page .preferences'],
  ['admin/users', '.admin-page .user-card'], ['admin/statistics', '.platform-page .metric']
]
const root = 'visual-results'
await mkdir(root, { recursive: true })
const browser = await launch(), servers = [], report = []
try {
  servers.push(await serve(process.env.H5_DIR || '../mobile/dist/build/h5', '/h5/'))
  servers.push(await serve())
  for (const width of [390, 1280]) {
    const pages = await Promise.all(servers.map(() => testPage(browser, width)))
    for (const [path, selector] of routes) {
      const name = `${width}-${path.split('?')[0].replace('/', '-')}`
      const images = await Promise.all(pages.map(async ({ page, errors }, i) => {
        const url = servers[i].url, type = i ? 'vue' : 'h5'
        if (path === 'login/index') await page.goto(url)
        else if (path === 'workbench/index') {
          await signIn(page, url)
          await page.locator('.el-message, .uni-toast').first().waitFor({ state: 'hidden' })
        } else await page.goto(`${url}#/pages/${path}`)
        try {
          await page.locator(selector).first().waitFor()
          await page.evaluate(() => document.fonts.ready)
          await page.waitForFunction(() => Array.from(document.images).every(img => img.complete))
          await page.waitForTimeout(350) // let H5 finish page transitions and resolve scroll position
          await page.mouse.move(0, 0)
          await page.evaluate(() => window.scrollTo(0, 0))
          assert.deepEqual(errors, [])
          assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), width, '页面横向溢出')
          return PNG.sync.read(await page.screenshot({ path: `${root}/${name}-${type}.png`, fullPage: true, animations: 'disabled' }))
        } catch (cause) {
          console.error(name, type, page.url(), errors, (await page.locator('body').innerText()).slice(0, 200))
          throw cause
        }
      }))
      const height = Math.max(...images.map(x => x.height))
      const [before, after] = images.map(image => {
        const padded = new PNG({ width, height })
        PNG.bitblt(image, padded, 0, 0, width, image.height, 0, 0)
        return padded.data
      })
      const diff = new PNG({ width, height })
      const pixels = pixelmatch(before, after, diff.data, width, height, { threshold: 0.1 })
      await writeFile(`${root}/${name}-diff.png`, PNG.sync.write(diff))
      const row = { name, h5Height: images[0].height, vueHeight: images[1].height, difference: `${(100 * pixels / (width * height)).toFixed(2)}%` }
      report.push(row)
      console.log(name, row.h5Height, row.vueHeight, row.difference)
    }
    await Promise.all(pages.map(({ page }) => page.close()))
  }
  await writeFile(`${root}/summary.json`, JSON.stringify(report, null, 2))
  const lines = [
    '# TaskFlow 页面截图对比', '',
    'Chrome 全页截图，视口 390 × 844 和 1280 × 900。两端使用相同的模拟数据、固定时间和减少动效设置。',
    '差异为 pixelmatch（阈值 0.1，忽略抗锯齿）识别的像素占比，红色为差异。固定底栏会出现在首屏底部。', '',
    '| 视口与页面 | 原 H5 | Vue 3 | 差异 | 高度（原 → 新） |', '|---|---|---|---|---|',
    ...report.map(({ name, h5Height, vueHeight, difference }) =>
      `| ${name} | [原图](${name}-h5.png) | [新图](${name}-vue.png) | [${difference}](${name}-diff.png) | ${h5Height} → ${vueHeight} |`)
  ]
  await writeFile(`${root}/README.md`, lines.join('\n') + '\n')
} finally {
  await browser.close()
  servers.forEach(server => server.close())
}
