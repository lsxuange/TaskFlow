# TaskFlow 管理员端第一阶段改造 · 独立验收报告

- 验收角色：测试验收（Test Engineer）
- 验收日期：2026-12-27
- 验收对象：工作区 `E:\project\TaskFlow`，基于提交 `aac1501` 之上的未提交改造（管理员端前端改造：`frontend/src/components/AdminLayout.vue`、`AdminMetricCard.vue`、`frontend/src/pages/admin/overview.vue`、`users.vue`、`statistics.vue`、`frontend/src/utils/adminMetrics.js`、`router/index.js`、`login/index.vue`、`App.vue`、`TfIcon.vue`；后端源码与 API 未改动）
- 验收结论：**通过**（清单 1–9 全部通过；无阻断/高/中级别缺陷；另有 2 项低级别遗留与若干残余风险见文末）
- 复验（2026-12-27 第二轮，修复批次定向复验）：**通过**（复验范围 1–7 全部通过，见第 0 节；首轮 2 项低级别问题已关闭；`tests/live.mjs` 仍未实际运行，见 0.7）
- 报告路径：`docs/test-report.md`；证据目录：`docs/test-evidence/`（42 张截图：首轮 32 + 复验 10）

## 0. 修复批次定向复验（第二轮，2026-12-27）

- 复验对象：同一工作区未提交的修复批次，涉及 `frontend/src/pages/admin/users.vue`（961–1150px 列宽压缩 + 容器横向滚动、移动端表头改为视觉隐藏并保留 ARIA 语义）、`frontend/src/components/AdminLayout.vue`（角色文案改由 `userStore.isAdmin` 推导）、`frontend/tests/browser.mjs` / `flows.test.mjs` / `live.mjs`（角色拆分夹具、旧用例适配、新增 4 个管理员用例）。后端代码未变。
- 复验结论：**通过**。
- 复验方式：真实后端（`backend/target/taskflow-server-0.1.0-SNAPSHOT.jar`）+ 真实 MySQL + 本机 Chrome（`vite preview` 提供新构建产物）；运行期未修改任何产品代码或测试文件，未执行 git 写操作。
- 自动化结果：复验脚本 **48 项检查全部通过**（0 失败、0 pageerror/console error）；`npm test` **16/16 通过**；`npm run build` 成功。

### 0.1 复验范围与结果

| # | 复验项 | 结论 | 结果与证据 |
| --- | --- | --- | --- |
| 1 | 构建 `npm run build` | **通过** | 退出码 0，`✓ built in 7.29s`（产出 `users-*.js`、`overview-*.js`、`statistics-*.js` 等） |
| 2 | 自动化测试 `npm test` | **通过** | `tests 16 / pass 16 / fail 0 / skipped 0 / cancelled 0 / todo 0 / duration_ms 18217.8`；变化性质为“适配 + 新增”，无删除或跳过，见 0.2 |
| 3 | 用户管理布局 961/1024/1100/1280（真实后端） | **通过** | 6 个视口共 35 项布局/交互检查通过（另 2 项无障碍检查计入 #5），见 0.3、`retest-users-*.png` |
| 4 | 角色文案与权限拦截 | **通过** | 普通用户 `/users/me` 503 进入 guardError 时顶栏显示“普通用户 · @r2accu2”，不再误标“管理员”；普通用户访问管理页仍被拦截且 0 次 `/api/admin/**`，见 0.4、[retest-guard-error-role.png](test-evidence/retest-guard-error-role.png) |
| 5 | 无障碍语义（390px） | **通过** | `ariaSnapshot` 保留 `table "用户列表"` / `rowgroup` / `row` / 7 个 `columnheader` / 49 个 `cell` 语义；视觉不变，见 0.5 |
| 6 | 回归冒烟（真实后端） | **通过** | 管理员登录→总览 7/7/0/12/5→用户管理搜索/详情/筛选/自保护/禁用启用→平台统计刷新→返回工作台；普通用户工作台登录与拦截均正常，见 0.6 |
| 7 | `tests/live.mjs` | **未运行（仍未验证）** | 仅静态复核 diff：按角色选择登录落点、改用侧边栏导航与 `.user-row` 行选择器、补齐返回工作台步骤；未实际执行，见 0.7 |
| 8 | 报告、证据、清理 | **通过** | 本报告已更新；新增 10 张复验截图；临时用户与脚本日志已清理；业务库回到基线；自启动服务已停止，见 0.8 |

### 0.2 自动化测试详情（#2）

- 命令：`cd frontend && npm test`（`pretest` 自动执行 `vite build`）→ 退出码 0。
- 用例分布：`domain.test.mjs` 3 项（未改动）+ `flows.test.mjs` 13 项 = 16 项，全部通过。
- 变化性质（`git diff -- frontend/tests/flows.test.mjs`：+122 / −10）：
  - 旧 9 个 flows 用例全部保留并适配（登录/注册/退出、401、任务看板、手机日程、触底与下拉刷新、复盘、管理员校验异常重试、偏好、通知深链）；唯一被替换的 `test(` 行是第 1 个用例改名（“管理员服务端校验” → “普通用户管理页服务端校验”，断言同步改为普通用户被导向个人页且不请求管理接口），不是删除用例。
  - 新增 4 个管理员用例：管理员登录进入管理总览（5 项 KPI、无用户端顶栏、仅请求 `/admin/statistics`、不请求 `/dashboard/summary`）、普通用户访问管理页被拦截且不请求管理接口、管理员用户管理（搜索、详情、禁用/启用 PATCH、自身行“当前账号”禁用）、管理员平台统计页加载与“刷新数据”。
  - 夹具 `tests/browser.mjs` 拆分为 `user`（USER）与 `admin`（ADMIN），`signIn` 按角色等待 `.overview-page .metric` 或 `.workbench .metric`；旧失败根因（夹具默认 ADMIN 与普通用户落点冲突）已消除。
  - 无 `skip`/`todo`/仅注释掉的用例。

### 0.3 用户管理布局复验（#3，真实后端，7 行数据：基线 4 + 临时 3）

测试数据：临时管理员 `r2accadmin`（id 979，昵称“验收管理员二轮”8 个汉字，自身行含“当前账号 · 不能禁用自己”提示）、临时普通用户 `r2accu1`（id 980，昵称 12 个汉字，长昵称压力用例）、`r2accu2`（id 981，昵称“验收用户二”5 个汉字）。

| 视口 | 页面级横向溢出 | 列表容器 / 表格 | 列与内容 | 结论 |
| --- | --- | --- | --- | --- |
| 961×900 | 无（doc 961/961） | 容器 655 → 表格 716（`min-width: 716px`，`overflow-x: auto`），内部可横向滚动 61px | 初始视口：用户 192、用户名 112、角色 92、状态 92；初始“用户”列表头完整可见；自身行昵称 122px 完整、提示单行 122×14.8 完整且不跨列；滚动后“操作”列表头与“禁用”按钮完整入视且 `elementFromPoint` 命中 | **通过**。→ [retest-users-961.png](test-evidence/retest-users-961.png)、[retest-users-961-scrolled.png](test-evidence/retest-users-961-scrolled.png) |
| 961 交互 | — | — | 点击行（账号单元格）打开详情（ID 981、`@r2accu2`）→ 关闭；横向滚动后点“禁用”→ 确认 → 行变为“已禁用”/按钮变“启用”（[retest-users-961-disabled.png](test-evidence/retest-users-961-disabled.png)）；再点“启用”→ 确认 → 恢复“正常” | **通过**。详情见 [retest-users-961-detail.png](test-evidence/retest-users-961-detail.png) |
| 1024×900 | 无（1024/1024） | 容器 718、表格 718，无需内部滚动，6 个可见列全部在容器内 | 用户 194 / 用户名 112 / 角色 92 / 状态 92 / 操作 160；自身行昵称 124px 完整、提示单行完整 | **通过**。→ [retest-users-1024.png](test-evidence/retest-users-1024.png) |
| 1100×900 | 无（1100/1100） | 容器 794、表格 794，无需内部滚动 | 用户 270；12 字长昵称 200px 完整显示（不截断）；自身行昵称/提示完整 | **通过**。→ [retest-users-1100.png](test-evidence/retest-users-1100.png) |
| 1280×900 | 无（1280/1280） | 容器 974、表格 974，无内部滚动 | 7 列全部显示（含“注册时间”156px），末列在容器内；自身行昵称 176px、12 字昵称完整 | **通过**。→ [retest-users-1280.png](test-evidence/retest-users-1280.png) |
| 768×900（回归） | 无（768/768） | 表格模式（`table-row`），容器 710/表格 710，无内部滚动；“注册时间”列按设计隐藏 | 用户 186 / 用户名 112；自身行昵称 116px 完整；提示换行为 2 行（116×29.7）不截断、不跨列 | **通过**。→ [retest-users-768.png](test-evidence/retest-users-768.png) |
| 390×900（回归，整页截图） | 无（390/390） | 卡片模式：行 `display: grid`，卡片 362×187.6；`thead` 视觉隐藏为 1×1 `position: absolute; clip-path: inset(50%); overflow: hidden`，不占位 | 7 张卡片字段完整，自身行昵称/提示完整 | **通过**。→ [retest-users-390.png](test-evidence/retest-users-390.png) |

列宽不重叠断言：所有桌面视口下同一行相邻单元格边界不交叠（容差 1px）、内容不越出所属单元格、头像 ≥30px、`.cell-user` ≥160px。

### 0.4 角色文案与权限拦截（#4）

- 普通用户（`r2accu2`）登录后，对 `GET /api/users/me` 注入 503（仅故障注入项）并访问 `#/pages/admin/users`：进入 guardError 状态（“权限校验失败”+“重试”），顶栏 `.admin-name`=`验收用户二`、`.admin-role`=`普通用户 · @r2accu2`、`.admin-user[title]`=`验收用户二 (@r2accu2)`，三处均**不含“管理员”**；期间 `/api/admin/**` 请求 0 次（仅 1 次 `/api/users/me`）→ [retest-guard-error-role.png](test-evidence/retest-guard-error-role.png)。
- guardError 恢复：放开 `/users/me` 后点击“重试”，普通用户被导向 `#/pages/user/index`（提示无权访问），`/api/admin/**` 仍为 0 次。
- 管理员（`r2accadmin`）同一故障注入：guardError 顶栏仍显示“管理员 · @r2accadmin”，重试通过后列表正常加载（修复未破坏管理员场景）。
- 普通用户正常访问管理页：`#/pages/admin/users` → `#/pages/user/index`（`.profile-page`），跳转过程仅新增 `GET /api/users/me`（2 次，含个人页自身刷新）与 `GET /api/settings`，`/api/admin/**` 增量 0。
- 源码复核：`AdminLayout.vue:83-90` 的 `isAdmin`/`adminName`/`adminRole` 仅依赖 `userStore.isAdmin` 与 `userStore.user.username`，与登录时角色缓存无关地反映 `/users/me` 结果。

### 0.5 无障碍语义（#5，390px）

- `page.locator('.users-page').ariaSnapshot()`（98 行）显示：`table "用户列表"` → 两个 `rowgroup` → 表头行含 7 个 `columnheader`（用户 ID、用户、用户名、角色、账号状态、注册时间、操作）；7 个数据 `row`、共 49 个 `cell`；自身行含 `text: 当前账号 · 不能禁用自己` 与 `button "当前账号" [disabled]`；操作按钮 `查看详情`/`禁用` 均可访问。表头虽视觉隐藏（1×1、`clip-path: inset(50%)`），仍在无障碍树中；视觉布局与首轮 390 卡片一致（样式仅改 thead 隐藏方式，模板补充 `role`/`scope`）。

### 0.6 回归冒烟（#6，真实后端）

- 管理员登录（`r2accadmin`）→ `#/pages/admin/overview`：5 项 KPI 数值 7/7/0/12/5，与 `GET /api/admin/statistics` 返回 `{userTotal:7,userEnabledCount:7,userDisabledCount:0,taskTotalCount:12,reviewTotalCount:5}` 一致；顶栏 `管理员 · @r2accadmin`；无 `.tf-web-header`/`.user-chip`；请求仅 `POST /api/auth/login`、`GET /api/users/me`、`GET /api/admin/statistics`（无 `/dashboard/summary`）。
- 侧边栏进入用户管理：自身行按钮“当前账号”且 `disabled`；搜索 `r2accu1` → 1 行（昵称完整）；点击昵称打开详情（ID 980）→ 关闭；清空搜索 → 7 行；筛选“禁用”→ “暂无匹配用户”空状态；切回“全部”→ 7 行。
- 平台统计页：5 项指标 7/7/0/12/5；点击“刷新数据”后 `GET /api/admin/statistics` 调用次数 2→3。
- 顶栏“返回工作台”→ `#/pages/workbench/index`。
- 普通用户 `r2accu2` 登录 → `#/pages/workbench/index`，工作台指标卡正常渲染；随后管理页拦截（见 0.4）。

### 0.7 `tests/live.mjs` 状态（#7）

- **未实际运行**（真实跨端联调需另行准备移动端与专用测试账号），该项保持“未验证”。
- 静态复核 diff（1 文件 +14/−10）：`login()` 按登录响应角色等待 `.overview-page` 或 `.workbench` 的 `.metric`；管理员段改为断言总览 5 项 KPI、无 `.tf-web-header`、改用侧边栏 `.nav-item` 进入“平台统计/用户管理”、触发行选择器改为 `.users-page .user-row`、调用 `刷新数据` 校验统计接口、末尾新增 `.topbar-back` 返回工作台。变更与当前已通过的真实页面结构一致（选择器均在本轮真实验证中使用过）。

### 0.8 上轮问题跟踪、新发现与观察

| 项 | 状态 | 说明 / 证据 |
| --- | --- | --- |
| 首轮低级别：`npm test` 9/12 失败（旧夹具与需求冲突） | **已关闭** | 夹具拆分角色，`npm test` 16/16 通过（0.2） |
| 首轮低级别（UX 观察）：1024px “用户”列过窄、昵称截断、提示折行 | **已关闭** | 1024px：自身行昵称 124px 完整、提示单行、12 字长昵称以省略号截断且不越界；961px 由容器横向滚动保证最小 716px 列宽（0.3） |
| 观察（提示级，非缺陷，不计入问题） | 12 个汉字的超长昵称在 961/1024/768 宽度下按 `.user-name` 既有 `ellipsis` 规则截断（如“超长昵称验收用…”）；8 字及以下昵称与自身提示在所有视口完整显示；完整昵称可在详情弹窗查看 | [retest-users-961.png](test-evidence/retest-users-961.png)、[retest-users-1024.png](test-evidence/retest-users-1024.png)、[retest-users-768.png](test-evidence/retest-users-768.png) |
| 观察（提示级，非缺陷） | 768px 下自身提示折为 2 行（第二行仅“己”字），不截断、不越界、不与相邻列重叠 | [retest-users-768.png](test-evidence/retest-users-768.png) |
| 新发现缺陷 | **无**（阻断/高/中/低均无） | — |

### 0.9 复验环境、临时数据与清理

- 环境：`frontend/dist`（本轮 `npm run build` 生成）+ `vite preview --port 4173 --strictPort --host 127.0.0.1`；真实后端 `java -jar target/taskflow-server-0.1.0-SNAPSHOT.jar`（`SPRING_DATASOURCE_USERNAME=root`、`SPRING_DATASOURCE_PASSWORD=$DB_PASSWORD` 环境变量覆盖，未改授权）；MySQL 9.3 `taskflow`；本机 Chrome（`playwright-core`）。
- 临时数据：通过 `POST /api/auth/register` 创建 `r2accadmin`(id 979)、`r2accu1`(id 980)、`r2accu2`(id 981)，仅 id 979 临时行用 SQL 置 `ADMIN`；验证期间仅对临时行 981 做过禁用/启用并已恢复 status=1。
- 清理：按 id+username 精确删除 3 个临时用户的 `sys_user`、`user_setting`、`task_category`（id 2974–2982）行；复核库回到基线——`sys_user` 4（id 1/2/485/975，均 status=1，1 名 ADMIN）、`task` 12、`review` 5、`user_setting` 4、`task_category` 9、`task_reminder` 26、`task_status_log` 28、`sys_notification` 20，无孤儿行；既有业务库行未被修改。
- 进程与文件：仅停止本轮自行启动的后端（PID 24292）与预览（PID 29740）；临时脚本目录 `frontend/.accept-tmp/` 与 `/tmp/tf-accept-*` 日志已删除；`git status` 与复验前一致（仍为改造方原有变更，无新增/改动文件）。

---

## 1. 验收环境

| 项目 | 实际值 |
| --- | --- |
| 前端 | `frontend/dist`（本次 `npm run build` 生成），由 `vite preview --port 4173 --host 127.0.0.1` 提供，`/api` 代理到 `http://localhost:18080` |
| 后端 | **真实后端**：`backend/target/taskflow-server-0.1.0-SNAPSHOT.jar`（2026-12-22 构建，本阶段后端源码未改）监听 `127.0.0.1:18080`，仅用环境变量 `SPRING_DATASOURCE_USERNAME=root`、`SPRING_DATASOURCE_PASSWORD`（本机 `DB_PASSWORD`）覆盖数据源；未修改任何数据库授权 |
| 数据库 | **真实本机 MySQL 9.3** `127.0.0.1:3306/taskflow` |
| 浏览器 | 本机 Chrome 159.0.8154.113，`playwright-core` 驱动（渠道 `chrome`，未新增依赖） |
| 运行时 | Node v22.23.5、npm 10.9.9（Git Bash 实际解析版本；满足 `engines`） |
| Mock 说明 | 除下列故障注入项外，全部为真实后端联调：**5.9 列表 503、5.10 详情 500、6.2 统计页 503、6.3 总览 503** 通过 Playwright `page.route` 仅对首个失败请求返回错误以验证错误/重试 UI（标注“故障注入”）。`npm test` 本身为离线测试（按其 README 拦截 `/api`） |

临时测试数据（真实库，结束已清理）：

- 通过 `POST /api/auth/register` 创建 3 个临时用户：`accadm43371a`(id 978)、`accusr43371a`(id 976)、`accusx43371a`(id 977)，密码 `AccTest2026x`；其中仅 id 978 这一临时行用 SQL 临时置为 `ADMIN` 以测试管理员端。
- 基线（造数前）：用户 4（admin/1、demo/2、xuange/485、tf8ui1222/975，均 status=1，1 名 ADMIN），任务 12，复盘 5。
- 清理后复核：用户 4（id/角色/状态与基线一致）、任务 12、复盘 5、`user_setting` 4、`task_category` 9，无孤儿行；临时用户 976/977/978 已按 id+username 精确删除。既有数据库行未被修改。

## 2. 检查清单结果

| # | 检查项 | 结论 | 关键证据 |
| --- | --- | --- | --- |
| 1 | 构建 `cd frontend && npm run build` | **通过** | `✓ built in 14.89s`，产出 `dist/assets/AdminLayout-*.js`、`overview-*.js`、`adminMetrics-*.js`、`users-*.js`、`statistics-*.js` |
| 2 | 现有测试 `npm test` 失败根因分析 + 普通用户流程只读验证 | **通过** | 12 项：3 通过（3 个领域单测 + 9 个 flows 全失败）。9 个失败**全部**是旧夹具预期冲突：`tests/browser.mjs:28` 夹具 `user.role='ADMIN'`，`tests/browser.mjs:88` 的 `signIn` 仍等待 `.workbench .metric`；`login/index.vue` 现按角色把 ADMIN 登录送入 `/pages/admin/overview`，`flows.test.mjs` 第 5–12 个用例因此超时于 `signIn`；第 1 个用例（flows.test.mjs:23）超时于 `flows.test.mjs:38` 等待 `.workbench .task-card`（登录响应 ADMIN → 管理总览 → 该用例 `/users/me` 覆盖为 USER → 守卫转到 `/pages/user/index`）。**非产品回归**：真实后端+真实浏览器只读验证普通用户完整流程（7.1–7.4）全部通过、0 控制台错误。未改动产品代码与测试文件 |
| 3 | 管理员登录与路由 | **通过** | 3.1–3.6 全部通过，见截图 `01`、`02`、`03` |
| 4 | 权限拦截 | **通过** | 4.* 4 项通过 + 真实后端 curl + `SecurityConfig.java:57` 复核 |
| 5 | 用户管理功能 | **通过** | 5.1–5.10 全部通过，见截图 `04`–`09` |
| 6 | 统计数据一致性、失败与重试 | **通过** | 6.1–6.3 全部通过，见截图 `10`–`12` |
| 7 | 普通用户端回归 | **通过** | 7.1–7.4 全部通过（真实后端），见截图 `user-*` |
| 8 | 布局 1440/1024/768/390 | **通过** | 8.* 共 18 项通过，见 `layout-*`、`sidebar-collapsed-1440.png`、`drawer-open-*.png`、`users-mobile-cards-390-full.png` |
| 9 | 证据记录 | **通过** | 本报告 + `docs/test-evidence/`（32 张） |

自动化验收脚本（临时，已删除）对真实后端共执行 **44 项检查，44 通过 / 0 失败**。

## 3. 逐项验证记录

### 3.1 构建（#1）

命令：`cd frontend && npm run build` → 退出码 0，`✓ built in 14.89s`。

### 3.2 现有测试（#2）

命令：`cd frontend && npm test`（另单跑 `node --test tests/domain.test.mjs tests/flows.test.mjs` 获取完整输出）。

- 结果：`tests 12 / pass 3 / fail 9`；3 个通过均为 `domain.test.mjs`（日历、任务校验、复盘校验）。
- 9 个失败（均在 `tests/flows.test.mjs`）：
  - 8 个（第 2–9 个用例：`flows.test.mjs:50/73/90/113/142/159/180/197`）失败在 `signIn`（`tests/browser.mjs:88`，等待 `.workbench .metric` 超时 12s）。原因：离线夹具 `/auth/login` 与 `/users/me` 均返回 `role: 'ADMIN'`，而新需求要求管理员登录进入 `/pages/admin/overview`，且 `/users/me` 仍返回 ADMIN 时守卫放行管理页 → 页面永远不会出现普通工作台。
  - 1 个（第 1 个用例 `flows.test.mjs:23`）失败在 `flows.test.mjs:38` 等待 `.workbench .task-card`。原因：登录夹具返回 ADMIN，登录页按新需求跳转管理总览；随后该用例把 `/users/me` 覆盖为 USER，守卫 `checkAdmin()` 判定非管理员并带提示重定向到 `/pages/user/index`，同样不会进入工作台。
- 结论：失败由“夹具默认管理员却在断言普通用户落点”的旧预期与本次需求直接冲突导致，不是产品回归。
- 普通用户流程只读验证（真实后端，未修改测试）：`7.1` 普通用户登录落点 `#/pages/workbench/index`（4 张指标卡）；`7.2` 任务/统计/我的三页真实数据渲染正常；`7.3` 390 宽度四页均无横向溢出；`7.4` 全程 0 个 pageerror/console error、0 次 `/api/admin/**` 请求、个人中心不显示管理入口。

### 3.3 管理员登录与路由（#3）

- 3.1 管理员（昵称 `Acc Admin`）表单登录后进入 `#/pages/admin/overview`；顶栏 `TaskFlow Admin / 管理总览`、返回工作台按钮、当前管理员（`Acc Admin` / `管理员 · @accadm43371a`）；侧边栏“管理总览/用户管理/平台统计/返回用户工作台”；欢迎区“欢迎回来，Acc Admin”；快捷入口“用户管理/平台统计/用户工作台”。→ `01-overview-admin-1440.png`
- 3.2 在管理总览刷新：仍停留 `#/pages/admin/overview`，未出现登录页。
- 3.3 已登录管理员访问根路径 `#/`：重定向到 `#/pages/admin/overview`。
- 3.4 已登录管理员访问 `#/pages/login/index`：重定向到 `#/pages/admin/overview`，不显示登录表单。
- 3.5 点击顶栏“返回工作台”进入 `#/pages/workbench/index`（`02-admin-workbench-1440.png`）；个人中心出现“用户管理/平台统计”管理入口，点击“用户管理”回到 `#/pages/admin/users`。
- 3.6 总览 5 项 KPI 与真实接口一致：用户总数 7 / 正常用户数 7 / 禁用用户数 0 / 任务总数 12 / 复盘总数 5，与 `GET /api/admin/statistics` 返回值逐项相等（7 = 基线 4 + 3 个临时用户）。

### 3.4 权限拦截（#4）

- 真实后端直连（curl）：管理员 `GET /api/users/me`、`/api/admin/statistics`、`/api/admin/users` 均 200；普通用户访问 `/api/admin/statistics`、`/api/admin/users` 均 **HTTP 403** `{"code":403,"message":"无权执行此操作"}`；匿名访问 `/api/admin/users` 为 **HTTP 401**；管理员 `PATCH /api/admin/users/978/status {"status":0}` 返回 **HTTP 400**“管理员不能禁用自己”。
- 源码复核：`backend/src/main/java/com/taskflow/config/SecurityConfig.java:57` `.requestMatchers("/api/admin/**").hasRole("ADMIN")` 保持不变。
- 浏览器（真实后端，普通用户会话）：依次访问 `#/pages/admin/overview`、`#/pages/admin/users`、`#/pages/admin/statistics` 均被重定向到 `#/pages/user/index`，弹出“无权访问管理员页面”；每次均只新增 1 次 `GET /api/users/me` 守卫请求，`/api/admin/**` 请求增量 **0**。
- 篡改 `localStorage`（`taskflow_pc_user.role='ADMIN'`）后强制重新加载应用并访问 `#/pages/admin/users`：守卫仍调用 `/api/users/me`（返回 USER），`/api/admin/**` 增量 0，角色被服务端结果写回 `USER`，重定向 `#/pages/user/index`，个人中心不显示管理菜单。→ 证明授权依据是服务端 `/users/me`（`frontend/src/utils/admin.js`）而非 localStorage。

### 3.5 用户管理（#5，真实后端 + 标注的故障注入）

- 5.1 表格加载：7 行、表头 7 列、右上角“共 7 位用户”，与 `GET /api/admin/users?page=1&pageSize=10`（total=7）一致。→ `03-users-admin-1440.png`
- 5.2 搜索：登录名子串 `accusr43371a` → 1 行；昵称子串 `AccUser` → 2 行（`@accusr43371a`、`@accusx43371a`）；无结果关键词 → “暂无匹配用户”空状态（`04-users-empty-search-1440.png`）；清空 → 恢复 7 行。
- 5.3 状态筛选：“禁用”→ 空状态（此时无禁用用户）；“全部/正常”→ 7 行。
- 5.4 详情：点击“查看详情”调用真实 `GET /api/admin/users/976`，弹窗字段 用户 ID 976 / 账号 accusr43371a / 昵称 AccUserTwo / 普通用户 / 正常 / 注册时间 2026-12-27 14:08:51，与接口一致。→ `05-user-detail-1440.png`
- 5.5 禁用：确认弹窗标题“禁用账号”、正文“确认禁用账号 accusr43371a？禁用后该用户无法登录，已有登录将失效。”（`06-disable-confirm-1440.png`）；确认后 toast“账号已禁用”、行内状态变为“已禁用”（`07-users-after-disable-1440.png`）；接口复核 status=0；该临时用户登录返回 HTTP 403“账号已被禁用，请联系管理员”；`userDisabledCount` 0→1。
- 5.6 筛选“禁用”→ 仅该 1 行，状态“已禁用”。
- 5.7 启用：确认弹窗“启用账号”；确认后 toast“账号已启用”、行消失（当前筛选为禁用）；接口 status=1；该用户登录恢复 HTTP 200；`userDisabledCount` 回到 0。
- 5.8 自身保护：管理员自己所在行按钮文案“当前账号”且 `disabled=true`，提示“当前账号 · 不能禁用自己”（`08-users-self-row-1440.png`）；后端 PATCH 自身返回 400“管理员不能禁用自己”，账号状态保持 1。
- 5.9（故障注入）用户列表首个 `GET /api/admin/users` 返回 503：显示 role=alert 的“用户列表加载失败”+“重试”，无数据行（`09-users-load-error-1440.png`）；放开拦截点击“重试”→ 恢复 7 行。
- 5.10（故障注入）详情首个 `GET /api/admin/users/976` 返回 500：弹窗内显示“用户详情加载失败”+“重试”；点击后正常显示详情字段。

### 3.6 统计数据（#6）

- 6.1 平台统计页 5 项卡片（用户总数 7、正常用户数 7、禁用用户数 0、任务总数 12、复盘总数 5）与 `GET /api/admin/statistics` 完全一致；说明文案标明“数据来自平台实时统计接口”。→ `10-statistics-1440.png`
- 6.2（故障注入）统计页首个请求 503：显示“平台统计加载失败”+“重试”（`11-statistics-error-1440.png`）；点击重试后 5 项指标恢复并与接口一致。
- 6.3（故障注入）管理总览首个请求 503：显示“平台统计加载失败”+“重试”（`12-overview-error-1440.png`）；重试后 5 项指标恢复并与接口一致。
- 无编造数据：两个页面均直接渲染 `/admin/statistics` 字段（`frontend/src/utils/adminMetrics.js` 仅配置标签/图标/描述），卡片数值与接口、数据库计数（4+3 用户、12 任务、5 复盘）三方一致。

### 3.7 普通用户端回归（#7，真实后端）

- 7.1 登录落点 `#/pages/workbench/index`，4 张指标卡渲染 → `user-workbench-1440.png`。
- 7.2 任务（`user-tasks-1440.png`）、统计（`user-statistics-1440.png`）、我的（`user-profile-1440.png`）真实数据渲染正常；个人中心无“用户管理/平台统计”入口。
- 7.3 390 宽度下工作台/任务/统计/我的 `scrollWidth == innerWidth`（390/390）。
- 7.4 全程 0 个 pageerror、0 个 console error（已按既有测试口径排除资源加载失败提示）、`/api/admin/**` 调用 0 次。

### 3.8 布局与交互（#8）

| 视口 | 页面 | 结果 |
| --- | --- | --- |
| 1440×900 | 总览/用户管理/平台统计 | 无横向溢出（doc/body=1440）；卡片、顶栏标题与右侧不重叠；表格模式（thead/table-row，表格 1134 / 容器 1136） |
| 1440×900 | 侧边栏折叠 | 248px → 76px（`main-left` 同步 76px，导航文字隐藏）→ 展开回 248px；`sidebar-collapsed-1440.png` |
| 1024×768 | 三页 | 无横向溢出（1024）；侧边栏固定 248px 可折叠；表格模式（718/720）；注册时间列按设计隐藏；“用户”列变窄，昵称省略、当前账号提示换行，无重叠 → `layout-users-1024.png` |
| 768×1024 | 三页 | 无横向溢出（768）；表格模式（710/712）；侧边栏隐藏于屏外，汉堡按钮可见 |
| 768×1024 | 移动抽屉 | 点击打开（x=0，宽 268，遮罩可见，打开态无溢出；`drawer-open-768.png`）；点击“平台统计”跳转后抽屉自动关闭 |
| 390×844 | 三页 | 无横向溢出（390）；用户管理切换为卡片模式（thead 隐藏、行 `display:grid`、7 张卡片，单元格无越界/重叠；`users-mobile-cards-390-full.png`） |
| 390×844 | 移动抽屉 | 打开（宽 268，无溢出；`drawer-open-390.png`），点击遮罩关闭 |

说明：`layout-overview/users/statistics-{1440,1024,768}.png` 为视口截图；390 为整页截图（`users-mobile-cards-390-full.png` 为 7 张卡片整页图）。

## 4. 发现的问题（按严重级别）

| 级别 | 问题 | 位置 / 证据 | 说明 |
| --- | --- | --- | --- |
| 阻断 / 高 / 中 | 无 | — | — |
| 低 | 旧自动化测试夹具与本次需求冲突，`npm test` 9/12 失败 | `frontend/tests/browser.mjs:28`（夹具 `user.role='ADMIN'`）、`browser.mjs:88`（`signIn` 等待 `.workbench .metric`）、`tests/flows.test.mjs:38`（等待 `.workbench .task-card`） | 不影响运行；按验收要求未修改测试。建议测试归属方后续把通用夹具改为普通用户，管理员用例单独注入 ADMIN 夹具/落点断言，否则 CI 会持续报红 |
| 低（UX 观察） | 1024px 宽度下用户表格“用户”列较窄：昵称截断为省略号、“当前账号 · 不能禁用自己”折成两行；注册时间列在 768–1240 隐藏 | `frontend/src/pages/admin/users.vue` 的 `@media (min-width: 768px) and (max-width: 1240px)`；`layout-users-1024.png` | 无溢出/重叠，不阻塞验收；可按需微调列宽 |

> 上表 2 项低级别问题均已在修复批次定向复验中关闭（见 0.8）；复验未发现新缺陷。

## 5. 未验证项与剩余风险

1. **浏览器覆盖**：仅在本机 Chrome 159（桌面视口 1440/1024/768 与 390 移动视口模拟，`hasTouch`）验证，未在其他浏览器或真机验证。
2. **加载更多分页 UI**：真实库含临时用户共 7 位（< pageSize 10），`加载更多（x / total）` 按钮未在真实数据上出现；分页参数与总数逻辑仅由接口返回与代码审阅确认（不属于清单必测项）。
3. **总览“刷新失败保留旧数据”分支**：`overview.vue` 中 `error && statistics` 的“刷新失败，当前展示上次加载的数据 + 重试”提示仅做代码审阅，未单独注入验证；首次加载失败+重试（6.3）已实测。
4. **管理页移动端下拉刷新**：`usePageScroll` 在管理页复用既有页面逻辑，未单独做手势实测（非清单要求）。
5. **旧测试技术债**：首轮 `npm test` 9 项失败（根因为旧夹具预期）——已在修复批次复验中关闭：`npm test` 16/16 通过（见 0.2）。
6. **数据源权限差异**：本机 `taskflow_dev` 口令不可用，真实后端以 `root` 环境变量覆盖连接；应用逻辑与 `/api/admin/**` 授权未改变，但生产部署应继续使用最小权限账号。

## 6. 证据清单（`docs/test-evidence/`）

- 管理总览/路由：`01-overview-admin-1440.png`、`02-admin-workbench-1440.png`、`03-users-admin-1440.png`
- 用户管理：`04-users-empty-search-1440.png`、`05-user-detail-1440.png`、`06-disable-confirm-1440.png`、`07-users-after-disable-1440.png`、`08-users-self-row-1440.png`、`09-users-load-error-1440.png`
- 统计与错误态：`10-statistics-1440.png`、`11-statistics-error-1440.png`、`12-overview-error-1440.png`
- 布局：`layout-{overview,users,statistics}-{1440,1024,768,390}.png`、`sidebar-collapsed-1440.png`、`drawer-open-768.png`、`drawer-open-390.png`、`users-mobile-cards-390-full.png`
- 普通用户端：`user-workbench-1440.png`、`user-tasks-1440.png`、`user-statistics-1440.png`、`user-profile-1440.png`
- 修复批次复验（第二轮，10 张）：[retest-users-961.png](test-evidence/retest-users-961.png)、[retest-users-961-scrolled.png](test-evidence/retest-users-961-scrolled.png)、[retest-users-961-detail.png](test-evidence/retest-users-961-detail.png)、[retest-users-961-disabled.png](test-evidence/retest-users-961-disabled.png)、[retest-users-1024.png](test-evidence/retest-users-1024.png)、[retest-users-1100.png](test-evidence/retest-users-1100.png)、[retest-users-1280.png](test-evidence/retest-users-1280.png)、[retest-users-768.png](test-evidence/retest-users-768.png)、[retest-users-390.png](test-evidence/retest-users-390.png)、[retest-guard-error-role.png](test-evidence/retest-guard-error-role.png)

## 7. 执行的命令与清理记录

- `cd frontend && npm run build`；`cd frontend && npm test`；`node --test tests/domain.test.mjs tests/flows.test.mjs`
- 后端：`cd backend && SPRING_DATASOURCE_USERNAME=root SPRING_DATASOURCE_PASSWORD=*** java -jar target/taskflow-server-0.1.0-SNAPSHOT.jar`（本机回环 18080，验收后已停止）
- 预览：`cd frontend && npx vite preview --port 4173 --strictPort --host 127.0.0.1`（验收后已停止）
- 临时脚本 `frontend/.accept-tmp/verify.mjs`、`clean-shots.mjs` 与 `/tmp/tf-accept-*` 日志均已删除；`.screenshots/` 未改动；`git status` 与验收前一致（仅原有改造文件，无产品代码/测试改动）
- 数据库清理：删除临时用户 978/977/976（仅本次注册的 3 行），复核基线恢复、无孤儿 `user_setting`/`task_category`
- 第二轮复验：`cd frontend && npm run build`、`cd frontend && npm test`（16/16）；真实后端与预览同上启动方式，复验脚本 `frontend/.accept-tmp/retest.mjs`（48 项）与截图补拍脚本 `clean-guard.mjs`、`clean-961.mjs` 运行后连同 `retest-result.json`、`aria-390.txt`、`/tmp/tf-accept-*` 日志一并删除；临时用户 979/980/981 及其 `user_setting`、`task_category`（2974–2982）行按精确条件删除，库复核回到基线；自启动的 java（PID 24292）与 node（PID 29740）已停止，18080/4173 端口已释放
