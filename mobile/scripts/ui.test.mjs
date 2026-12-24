import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { parse } from 'vue/compiler-sfc'

const root = new URL('../', import.meta.url)
const read = file => readFile(new URL(file, root), 'utf8')
const sourceFiles = [
  'App.vue', 'uni.scss', 'pages.json', 'components/AppHeader.vue', 'components/TfAction.vue',
  'components/SpotlightCard.vue', 'components/MagneticButton.vue', 'components/CountUp.vue',
  'components/TrendBars.vue', 'components/TaskCard.vue', 'pages/workbench/index.vue',
  'pages/task/list.vue', 'pages/schedule/index.vue', 'pages/statistics/index.vue',
  'pages/review/list.vue', 'pages/login/index.vue', 'pages/user/index.vue'
]

test('all redesigned Vue files parse and use the new theme tokens', async () => {
  for (const file of sourceFiles.filter(file => file.endsWith('.vue'))) {
    const source = await read(file)
    const result = parse(source, { filename: file })
    assert.equal(result.errors.length, 0, `${file}: ${result.errors.join('; ')}`)
  }
  const app = await read('App.vue')
  const theme = await read('uni.scss')
  assert.match(app, /--tf-mist-blue: #\{\$tf-mist-blue\}/)
  assert.match(app, /prefers-reduced-motion: reduce/)
  assert.match(app, /uni-tabbar.*display: none/s)
  assert.match(theme, /\$tf-mist-blue: #c9e2f6/)
  assert.match(theme, /\$tf-cobalt-blue: #038dec/)
  assert.match(theme, /\$tf-amber: #f5a623/)
})

test('desktop shell and interaction components use bounded motion primitives', async () => {
  const header = await read('components/AppHeader.vue')
  const spotlight = await read('components/SpotlightCard.vue')
  const magnetic = await read('components/MagneticButton.vue')
  const motion = await read('utils/motion.js')
  assert.match(header, /position: sticky/)
  assert.match(header, /min-width: 768px/)
  assert.match(spotlight, /radial-gradient/)
  assert.match(spotlight, /transform: translate3d\(var\(--tf-x/)
  assert.match(magnetic, /translate3d\(var\(--tf-x/)
  assert.match(motion, /requestAnimationFrame/)
  assert.match(motion, /prefers-reduced-motion: no-preference/)
  assert.match(motion, /removeEventListener\('pointermove'/)
})

test('dashboard and statistics preserve count-up and accessible chart table fallback', async () => {
  const workbench = await read('pages/workbench/index.vue')
  const statistics = await read('pages/statistics/index.vue')
  const trend = await read('components/TrendBars.vue')
  assert.match(workbench, /<CountUp/)
  assert.match(workbench, /<SpotlightCard/)
  assert.match(workbench, /<MagneticButton/)
  assert.match(statistics, /<TrendBars title=/)
  assert.match(statistics, /<CountUp/)
  assert.match(trend, /role="table"/)
  assert.match(trend, /@mouseenter/)
  assert.match(trend, /@focus/)
  assert.match(trend, /forced-colors: active/)
})

test('mobile and desktop navigation remain configured separately', async () => {
  const pages = JSON.parse(await read('pages.json'))
  assert.equal(pages.tabBar.list.length, 5)
  assert.equal(pages.globalStyle.navigationStyle, 'custom')
  const header = await read('components/AppHeader.vue')
  assert.match(header, /#ifdef H5/)
  assert.match(header, /#endif/)
  assert.match(await read('App.vue'), /\.uni-tabbar,\s*\.uni-tabbar-bottom,\s*\.uni-tabbar-top/)
})

test('high-frequency actions use the accessible shared action component', async () => {
  const files = ['pages/task/list.vue', 'pages/schedule/index.vue', 'pages/notification/list.vue', 'pages/user/index.vue', 'pages/admin/users.vue']
  for (const file of files) {
    const source = await read(file)
    assert.match(source, /<TfAction/, `${file} should use TfAction`)
  }
  assert.doesNotMatch(await read('components/TaskCard.vue'), /<button\b/)
  assert.doesNotMatch(await read('pages/workbench/index.vue'), /<button\b/)
})
