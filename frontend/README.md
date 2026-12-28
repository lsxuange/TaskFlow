# TaskFlow PC 前端

《软件工程综合实践》独立 Vue 3 工程。复用移动端的业务规则、组件布局、主题、动效和接口契约，不依赖 Uniapp、HBuilderX、移动端构建产物或其他工程的 `node_modules`。安装、开发、测试和生产构建都在本目录完成；仅可选的截图对比需要一份已构建的移动端 H5 作为基线。

## 本地运行

推荐 Node.js 20.19+ 或 22.12+ 和 npm。进入 `frontend`，首次安装后启动：

```sh
npm ci
npm run dev
```

打开终端中 Vite 打印的地址，默认 http://localhost:5173/ 。登录、注册和业务数据需要已有的 TaskFlow 后端运行在 `http://localhost:18080`。开发和预览服务把 `/api` 原样转发到该地址，不修改后端、数据库或接口。移动端 H5 的 5174 端口可以同时使用。

如需直接访问其他后端，在本目录创建 `.env.local`，写入例如 `VITE_API_BASE_URL=http://localhost:18086/api`，再重启 Vite 或重新构建。该值会编译进前端，不要在其中放置密钥。跨域直连时后端需允许相应来源。

```sh
npm run build
npm run preview
```

生产构建输出至 `dist/`。默认以站点根目录为基准请求 `/static/`、`/assets/` 和 `/api/`。Vite 代理只在开发和预览时运行。源码交付保留本目录及锁文件，无需打包 `node_modules/`、`dist/`、本地环境配置和 `visual-results/`。

## 工程结构

| 位置 | 职责 |
| --- | --- |
| `src/main.js`、`src/App.vue` | Vue 3 应用、Pinia、Element Plus 中文配置、标签页缓存和操作菜单 |
| `src/router/index.js` | Vue Router 哈希路由、页面标题、登录和管理员守卫 |
| `src/pages/` | 14 个页面，路径与移动端 H5 的 `#/pages/...` 对应 |
| `src/components/` | 原有 13 个组件及新增的 `TabBar`、`TfIcon`、`TfPopup`、`TfDate` |
| `src/store/` | 用户与偏好设置，含合并保存、失败回滚和切换账号时的状态重置 |
| `src/api/`、`src/utils/request.js` | 10 个业务接口模块、Axios 实例、Bearer 请求头、统一响应及错误处理 |
| `src/utils/storage.js` | `localStorage` 读写，存储不可用时在当前页面内存中临时保存 |
| `src/composables/pageScroll.js` | 下拉刷新、滚动触底、页面切换时注册和移除监听器 |
| `src/styles/`、`public/static/` | 主题变量、响应式样式、Element Plus 样式覆盖、图标及插图 |
| `tests/` | 业务规则测试、浏览器交互回归和可复现截图对比 |

### 页面和交互

- 登录/注册、工作台、任务列表（含看板）、任务详情、任务编辑、日程、通知中心、复盘列表、写复盘、复盘详情、数据统计、个人中心、用户管理、平台统计。
- 768px 起使用桌面导航；更窄时在工作台、任务、日程、复盘和我的五个主页面显示底栏。主页面由 `KeepAlive` 缓存，切回时刷新数据；详情和编辑页根据查询参数初始化。退出或登录失效清空缓存。
- 进入管理员页面前请求 `GET /api/users/me`，不以本地角色作为授权依据。校验失败只显示重试状态，不读取管理员数据。实际访问权限由后端裁决。
- Axios 以 HTTP 2xx 且响应 `code === 200` 为成功，返回 `data`。登录和注册不附带令牌；受保护请求遇到 HTTP 401 会清理登录状态并返回登录页。过期会话的迟到响应不会影响新会话。
- 日期字段使用 `YYYY-MM-DD` 字符串，保留“今”标记和截止日期限制。日程的日、周、月视图沿用移动端日历逻辑。弹层采用 Element Plus 的对话框和日期浮层；触屏从页面顶部下拉约 72px 后松开即可刷新支持该操作的页面。
- 原有样式按 750 设计宽度换算为标准 `rem`，超过 480px 回到 375px 基准；保留桌面断点、卡片、渐变、数字滚动、按钮和聚光动效，以及减少动效偏好。

## 验证

```sh
npm test
npm run compare
```

两个命令都会先构建当前源码。使用 `playwright-core` 驱动本机 Chrome；若浏览器不在默认位置，可设置 `CHROME_PATH` 指向本地 Chrome 或 Edge 可执行文件。测试拦截 `/api/`，用固定数据和时间执行，不登录真实账号、不写数据库，也不替代真实后端联调。测试应使用默认接口前缀。

- `npm test`：验证日历边界、表单校验与部分更新、登录与退出、401、管理员校验与重试、任务看板、日期清除、放弃修改确认、下拉刷新和触底加载、日程嵌套弹窗、复盘关联任务、偏好保存与通知跳转。
- `npm run compare`：只读加载默认基线 `../mobile/dist/build/h5/`。若没有该目录，可用 `H5_DIR` 指向已构建的移动端 H5 根目录（包含 `index.html`、`assets/` 和 `static/`）。不会编译或写入移动端。分别以 390 × 844 和 1280 × 900 的视口采集 14 个页面的整页截图，使用 pixelmatch 对比，生成 `visual-results/README.md`、`summary.json`、两端截图和差异图。固定底栏显示在首屏底部，长截图中下方仍有可滚动内容。
- 比对针对固定示例状态，不覆盖所有弹层、数据长度或浏览器。图标、原生输入控件与日期弹层的渲染存在差异，不以逐像素完全相同为验收标准。

新工程与移动端独立维护。后续变更业务规则或页面时，需分别更新两端并重新对比。PC 前端与移动端都连接同一后端（默认 `http://localhost:18080`），跨端真实联调脚本位于 `tests/live.mjs`，其最近一次 8/8 结果保存在 `visual-results/live/result.json`。
