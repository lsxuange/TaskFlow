const path = require('node:path')
const { spawnSync } = require('node:child_process')

const projectRoot = path.resolve(__dirname, '..')
const cli = require.resolve('@dcloudio/vite-plugin-uni/bin/uni.js', { paths: [projectRoot] })
const result = spawnSync(process.execPath, [cli, ...process.argv.slice(2)], {
  stdio: 'inherit',
  cwd: projectRoot,
  env: { ...process.env, UNI_INPUT_DIR: projectRoot }
})

if (result.error) {
  throw result.error
}
if (result.signal) {
  process.kill(process.pid, result.signal)
}
process.exit(result.status ?? 1)
