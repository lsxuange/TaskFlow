    # TaskFlow 移动端

使用 Uniapp（Vue 3）+ Vite + Pinia + uni-ui。批次 1～7 已完成认证、任务、日程、通知、复盘、个人统计与设置、昵称编辑，以及独立的管理员用户管理/平台统计页，共 14 个页面。头像选择延后；批次 8 已完成 H5 两闭环及 Android 模拟器基座核心闭环，签名 APK/IPA 未生成。

## 目录说明

```text
taskflow-app/
├─ pages.json               # 页面路由、easycom 与底部 TabBar
├─ manifest.json            # 应用配置（Vue 3 / H5 / App）
├─ App.vue                  # 全局样式、登录态启动跳转与 401 事件同步
├─ main.js                  # 创建 Vue 3 应用并安装 Pinia
├─ vite.config.js           # Vite 配置（H5 开发端口 5174）
├─ scripts/uni-cli.cjs      # 设置项目绝对路径为 UNI_INPUT_DIR 后调用 Uni CLI
├─ pages/
│  ├─ login/index.vue       # P0 登录 / 注册（页内切换）
│  ├─ user/index.vue        # P11 个人中心与昵称编辑
│  ├─ workbench/index.vue   # P1 真实工作台
│  ├─ task/ schedule/       # 任务闭环与日程规划
│  └─ notification/ review/ statistics/ admin/  # 已接通的业务页面
├─ components/
│  └─ TaskCard.vue / MonthCalendar.vue / CategoryManager.vue / EmptyState.vue
├─ api/                     # 接口封装（按业务模块拆分，含 admin）
├─ utils/request.js         # baseUrl、Bearer Token、401 处理与错误 Toast
├─ store/user.js            # Pinia 用户与 Token 状态
└─ static/                  # Logo、默认头像、TabBar 图标
```

## 启动 H5

先启动 `taskflow-server`（默认 `127.0.0.1:18080`），再执行：

```powershell
npm install
npm run dev:h5
```

访问 `http://localhost:5174`。`utils/request.js` 中 `BASE_URL` 默认为 `http://localhost:18080/api`，可用 `VITE_API_BASE_URL` 覆盖；开发端口在 `vite.config.js` 中设置为 `5174` 且启用 `strictPort`。

独立联调示例：`$env:VITE_API_BASE_URL='http://localhost:18086/api'` 后执行 `node scripts/uni-cli.cjs --port 5176`。此变量在开发／构建时读取，不是发行包运行时配置。

构建 H5：

```powershell
npm run build:h5
```

产物输出到 `dist/build/h5/`，其中 `static/` 静态资源会一并复制。`package.json` 的脚本通过 `scripts/uni-cli.cjs` 以绝对路径设置 `UNI_INPUT_DIR`，避免相对路径在 Windows 生产构建时漏复制 `static/`。

## HBuilderX / App

工程采用根目录式 Uniapp 结构，可直接用 HBuilderX 导入 `taskflow-app/` 并在 HBuilderX 中运行 H5 或 App（HBuilderX 内置编译器不依赖 npm 脚本）。若使用命令行构建 App，可执行 `npm run dev:app` 或 `npm run build:app`。

App 真机联调时，将 `utils/request.js` 中的 `BASE_URL` 改为电脑局域网地址（如 `http://192.168.x.x:18080/api`），并确认手机与电脑在同一网络；批次 1 已完成 H5 浏览器联调；批次 2 已完成 H5 构建和后端真实数据库回归，App 真机与打包验证安排在阶段节点执行。

## 日程与复盘入口

- 日程默认今天／日视图，切换日／周／月保留选中日期，周一开始；周／月统计与下方当日列表分别加载并可重试。
- 未安排任务使用 S4 分页与四项状态筛选；安排、改期、移出日程均在 P5 调用 T8，不进入完整编辑页。
- 新建路由支持可选 `planDate=yyyy-MM-dd`，仅新建模式预填。保存或详情返回时由 P5 `onShow` 刷新。
- 日期请求使用序号防止旧响应覆盖新选择；任务卡操作期间防止重复提交。任务详情关联复盘单独加载、单独重试，不阻断任务主体。
- T11 显示真实复盘标题、日期和摘要，批次 5 已接通复盘创建／详情及双向任务入口。T8 改期后提交成功会即时检查到期提醒；每日 08:00 扫描到期提醒，通知中心提供筛选、详情、已读和任务跳转。

复盘 P7～P9 支持每日／事项复盘、搜索筛选分页、每日唯一预检及冲突恢复、四组当天任务参考、可选关联任务、编辑与删除。`npm run test:review` 执行页面脚本交互测试，真实移动视口记录见 `docs/TaskFlow-批次5验收记录.md`。
- 工作台通过 D1 聚合今日任务、完成率、逾期、即将到期、今日复盘摘要及最新通知；任务状态操作完成后刷新汇总。
- `npm run test:schedule` 执行日期边界测试；`npm run build:h5` 构建。移动视口验证记录与截图见 [批次 3 验收记录](../docs/TaskFlow-批次3验收记录.md)。
- `npm run test:batch4` 执行通知与工作台脚本交互测试（模拟 API，6 项）；本批已完成真实浏览器 390×844 移动视口联调，见[批次 4 验收记录](../docs/TaskFlow-批次4验收记录.md)。

## 批次 6：统计与设置

- P10 接通 ST1～ST4：任务概览、7 日／8 周／6 月完成趋势、四优先级分布、复盘计数、30 天每日复盘分布与最近复盘跳转。分区独立重试、下拉刷新和旧响应隔离；图表使用 `TrendBars`，不引入图表库。
- P11 设置区支持四个提醒开关与默认 LIST／BOARD，300ms 防抖合并、串行保存，失败回退已确认值。总开关关闭时子开关置灰并保留值。
- `store/settings.js` 缓存按账号隔离；退出／失效清空。首次进入任务页读取默认视图，页内切换只影响本页；更改偏好后的下次进入应用新值。进入时遇到尚未完成的设置保存，会等待结果。
- `npm run test:batch6` 执行新增 11 项交互测试；全部前端测试：`node --test scripts/*.test.mjs`（33 项）。真实 H5 联调见[批次 6 验收记录](../docs/TaskFlow-批次6验收记录.md)。

## 认证交互约定

- 登录 / 注册接口调用 `request` 时传入 `{ auth: false }`，其 401/403 仅作为业务错误 Toast，不执行登录态失效跳转。
- 受保护接口请求自动附带 `Authorization: Bearer <token>`；返回 401 时清除 `taskflow_token` 与 `taskflow_user`，回到登录页并提示“登录已失效，请重新登录”。
- 登录态与用户信息通过 `uni.setStorageSync` 持久化，键名为 `taskflow_token`、`taskflow_user`；`store/user.js` 负责 Pinia 状态同步。
- 设置缓存键 `taskflow_settings` 同步清除；旧登录请求的迟到响应不会清除新账号登录态或显示过时错误。
- 登录成功进入工作台；修改密码成功与退出登录都会清除本地登录态并回到登录页；修改密码按后端约定不注销服务端旧 Token，客户端需使用新密码重新登录。

## 批次 7 验证

`npm run test:batch7` 覆盖新增 14 项交互；`node --test scripts/*.test.mjs` 全量 47/47，`npm run build:h5` 通过。P12 只请求 AD1～AD3，P13 独立请求 AD4。真实移动视口、故障恢复与测试数据清理见[批次 7 验收记录](../docs/TaskFlow-批次7验收记录.md)。

## 批次 8 最终验证

前端 npm.cmd test 为 47/47；H5 与 App 资源构建通过；通知分页使用 uni-load-more，实际使用 uni-ui 组件 5 种。Android 基座经 HBuilderX 5.39 + MuMu Android 15 验证登录、日程创建/执行/完成、事项复盘、通知和已读。详细设备连接、API 地址、源码清理和发行包边界见[打包与交付说明](../docs/TaskFlow-打包与交付说明.md)。
