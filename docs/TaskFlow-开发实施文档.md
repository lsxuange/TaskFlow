# TaskFlow 开发实施文档

> 版本：v1.2（2026-12-25 对齐双端架构与批次 8 最终交付）
> 依据：《TaskFlow-需求规格说明书.md》《TaskFlow-需求分析决议记录.md》《TaskFlow-数据库设计草案.md》（v0.4.1）《TaskFlow-接口契约文档.md》（v0.3）《TaskFlow-移动端页面与交互设计说明.md》《TaskFlow-开源项目调研与设计借鉴.md》
> 适用范围：`backend/` Spring Boot 3 后端、`frontend/` 独立 Vue 3 PC Web 前端、`mobile/` Uniapp 移动端、数据库脚本及 P3～P5 阶段开发与联调
> 开发策略：**设计先冻结，骨架先统一，功能纵向切片，每片联调可演示**
> 修订说明：v1.1 按决议 #22~#31 对齐交互设计说明的页面路由与组件清单，同步快捷改优先级、摘要字段、2000 字符上限、禁用账号 Token 401、个人资料与分类排序、完成通知与提醒扫描边界等约定；v1.2 按决议 #32/#33/#34 更新为 14 个页面、PC 前端与移动端独立工程、`backend/`/`frontend/`/`mobile/` 目录、父子接口范围与当前验证状态。

## 批次 7 审定实现约定（2026-12-22）

本约定替代原批次 7 管理员合页及头像选择安排：P12 用户管理（AD1～AD3）与新增 P13 平台统计（AD4）独立成页，P11 分别提供 ADMIN 入口，总页面数 14。本批只增加昵称编辑，不增加头像选择。分类与设置进行体验收尾。无数据库迁移和新增依赖；App 真机与最终交付整理留批次 8。

## 2026-12-25 PC 前端补充约定

《软件工程综合实践》的 PC Web 端独立建在 `frontend/`，采用 Vue 3.5 + Vite 7 + Element Plus 2 + Pinia 3 + Vue Router 4 + Axios，不依赖 Uniapp、HBuilderX、移动端产物或其他工程的 `node_modules`。PC 端复用移动端的 14 个页面路径、业务规则、主题与接口契约，默认开发端口 5173，`/api` 代理到 `http://localhost:18080`；移动端继续在 `mobile/` 维护 H5 / App。后端目录为 `backend/`，JAR 文件名仍为 `taskflow-server-0.1.0-SNAPSHOT.jar`。本条对应决议 #34。

## 1. 总体开发策略

采用“数据库与接口契约先行 + 公共骨架统一搭建 + 按功能纵向切片”的开发方式。

### 1.1 三条基本原则

1. **契约优先**：数据库设计 v0.4.1 与接口清单 v0.3 作为开发基线，表结构、字段、枚举、错误码、日期口径以文档为准；开发中发现需要调整时，先同步修改两份设计文档，再改代码，禁止代码与文档各自演化。PC 前端与移动端共用同一套 48 个接口。
2. **纵向切片**：每个功能切片内部按“后端接口 → 前端页面 → 联调 → 自测记录”完成，不把全部后端写完再统一做前端，保证每个阶段都有可运行、可演示的闭环。
3. **公共能力只做一次**：统一响应、异常处理、JWT 鉴权、数据归属校验、日期时区、请求封装、登录态、分页加载等公共能力在骨架阶段一次做好，后续模块直接复用。

### 1.2 切片完成标准（Definition of Done）

每个功能切片同时满足以下条件才算完成：

- 对应接口已按接口清单 v0.3 实现，参数校验、错误码、权限与归属校验符合文档。
- 对应 PC 页面与移动端页面按计划完成并接入接口，主流程可走通；两端共享业务规则但各自维护代码。
- 涉及写入的操作有成功/失败提示，删除、完成等高风险操作有二次确认。
- 该切片的测试要点已自测通过，并记录测试截图或结果。
- 本批 AI 辅助代码已完成人工审查并补充开发日志。
- 无已知阻塞性缺陷遗留到下一批。

## 2. 工程目录规划

当前仓库包含 `docs/` 设计文档、`sql/` 数据库脚本、`backend/` 后端工程、`frontend/` 独立 PC 前端工程与 `mobile/` Uniapp 移动端工程，结构如下：

```text
TaskFlow/
├─ docs/                              # 设计文档、开发日志、阶段审查记录
├─ sql/
│  ├─ schema.sql                      # 建库建表脚本（最终交付物）
│  └─ data.sql                        # 初始化数据（管理员、演示数据）
├─ backend/                           # Spring Boot 3 后端
│  ├─ pom.xml
│  ├─ config/application.example.properties
│  ├─ README.md
│  └─ src/main/
│     ├─ java/com/taskflow/...
│     └─ resources/application.yml
├─ frontend/                          # 独立 Vue 3 PC Web 前端
│  ├─ package.json / package-lock.json
│  ├─ vite.config.js
│  ├─ index.html
│  ├─ README.md
│  ├─ src/
│  │  ├─ pages/                       # 14 个页面
│  │  ├─ components/                  # 17 个组件
│  │  ├─ store/ / api/ / utils/ / composables/ / styles/
│  │  ├─ router/index.js
│  │  ├─ App.vue / main.js
│  ├─ public/static/
│  └─ tests/                          # 交互测试、截图对比、真实联调
├─ mobile/                            # Uniapp（Vue 3）移动端
│  ├─ pages.json / manifest.json
│  ├─ package.json / package-lock.json
│  ├─ README.md
│  ├─ scripts/uni-cli.cjs             # 绝对路径设置 UNI_INPUT_DIR
│  ├─ pages/ / components/ / api/ / utils/ / store/ / static/
│  └─ App.vue / main.js / vite.config.js
└─ README.md                          # 项目总览、启动方式、目录说明
```

### 2.1 后端包结构建议

```text
com.taskflow
├─ TaskFlowApplication
├─ common
│  ├─ R.java / PageResult.java
│  ├─ ErrorCode.java
│  ├─ exception/BusinessException.java / GlobalExceptionHandler.java
│  ├─ enums/（Priority、TaskStatus、ReminderType、NotificationType、ReviewType、Role）
│  └─ util/（DateUtils、SecurityUtils）
├─ config
│  ├─ SecurityConfig.java
│  ├─ MybatisPlusConfig.java
│  ├─ WebMvcConfig.java（CORS）
│  └─ JacksonConfig.java（日期格式与时区）
├─ security
│  ├─ JwtUtil.java
│  ├─ JwtAuthenticationFilter.java
│  └─ LoginUser.java
├─ controller
│  ├─ AuthController / UserController / TaskController / CategoryController
│  ├─ ScheduleController / NotificationController / ReviewController
│  ├─ DashboardController / StatisticsController / SettingController / AdminController
├─ service + service/impl
├─ mapper
├─ entity
├─ dto（请求参数 + Bean Validation）
├─ vo（响应对象）
└─ job/ReminderScanJob.java
```

### 2.2 页面与路由（以交互设计说明为准）

PC 端与移动端共用以下 14 个页面路径（PC 路由定义在 `frontend/src/router/index.js`，移动端注册在 `mobile/pages.json`）。底部 TabBar 固定 5 个入口：首页、任务、日程、复盘、我的；通知中心从首页入口进入并展示未读角标。PC 端 768px 起使用桌面顶部导航，窄屏时切换为顶部简化导航和底部 5 项 Tab。

| 编号 | 页面 | 路由 | 说明 |
| --- | --- | --- | --- |
| P0 | 登录 / 注册 | `/pages/login/index` | 页内切换登录 / 注册模式；登录成功进入 P1 |
| P1 | 工作台 | `/pages/workbench/index` | 今日统计、今日任务、即将到期、今日复盘摘要、最新通知、快捷创建 |
| P2 | 任务列表 | `/pages/task/list` | 列表/看板切换、筛选、搜索、快捷改状态/优先级、分页加载、下拉刷新 |
| P3 | 任务详情 | `/pages/task/detail` | 完整信息、注意事项、状态历史、关联复盘、快捷改优先级 |
| P4 | 创建 / 编辑任务 | `/pages/task/edit` | 通过 `id` 参数区分创建与编辑 |
| P5 | 日程页面 | `/pages/schedule/index` | 日/周/月视图切换，安排任务到日期 |
| P6 | 通知中心 | `/pages/notification/list` | 分页、筛选未读、单条已读、全部已读 |
| P7 | 复盘列表 | `/pages/review/list` | 类型筛选、日期筛选、关键词搜索 |
| P8 | 复盘编辑页 | `/pages/review/edit` | 每日复盘/事项复盘两种模式 |
| P9 | 复盘详情页 | `/pages/review/detail` | 完整内容与关联任务 |
| P10 | 数据统计页 | `/pages/statistics/index` | 任务统计、趋势、优先级分布、复盘统计 |
| P11 | 个人中心 | `/pages/user/index` | 个人资料、改密、退出、设置、分类管理、管理员双入口 |
| P12 | 管理员-用户管理 | `/pages/admin/users` | AD1～AD3，仅 ADMIN |
| P13 | 管理员-平台统计 | `/pages/admin/statistics` | AD4，仅 ADMIN |

### 2.3 移动端目录与组件规划

- `api/`：按模块拆分为 `auth.js`、`user.js`、`task.js`、`category.js`、`schedule.js`、`notification.js`、`review.js`、`dashboard.js`、`statistics.js`、`setting.js`、`admin.js`，统一调用 `utils/request.js`。
- `utils/request.js`：统一 `baseUrl`、自动携带 `Authorization: Bearer <token>`、解析统一响应、处理 HTTP 状态码与业务 `code`、401（含 Token 失效、被禁用账号）清理登录态并跳转登录页、错误 Toast、防重复提示。
- `store/`：`user.js` 管理 Token、用户信息、角色；`settings.js` 缓存个人设置（含 `defaultTaskView`），按账号隔离，退出或 401 时清除。
- 实际组件：任务卡片、月历、分类管理、空状态等自定义组件按页面复用；实际使用 5 种 uni-ui 组件（含 `uni-popup`、`uni-load-more`、`uni-icons` 等）。
- 适配与体验：以 rpx 适配移动端，处理刘海屏/底部安全区；列表页实现触底加载与下拉刷新；删除任务、删除分类、删除复盘、完成任务等写操作使用 `uni-popup` / 弹窗二次确认。
- 加分项：自定义 TabBar、骨架屏、离线缓存、条件编译按余力实施，不影响主线交付。

### 2.4 PC 前端目录与组件规划

- `src/pages/`：14 个页面，路径与移动端 `#/pages/...` 对应。
- `src/components/`：17 个组件，包括原有 13 个组件及 `TabBar`、`TfIcon`、`TfPopup`、`TfDate`，用于底部导航、图标、弹层和日期选择。
- `src/router/index.js`：Vue Router 哈希路由、页面标题、登录守卫和管理员守卫；进入管理员页面前实时请求 `GET /api/users/me`，不以本地角色作为授权依据。
- `src/store/`：Pinia 用户与偏好设置，支持合并保存、串行写入、失败回滚和切换账号重置。
- `src/api/` 与 `src/utils/request.js`：10 个业务接口模块、Axios 实例、Bearer 请求头、统一响应与错误处理；登录/注册不附带令牌，受保护请求 401 清理登录态并返回登录页。
- `src/composables/pageScroll.js`、`src/utils/storage.js`：下拉刷新、滚动触底、页面切换监听注册与移除、`localStorage` 读写降级。
- `src/styles/`、`public/static/`：主题变量、响应式样式、Element Plus 样式覆盖、图标与插图。主页面由 `KeepAlive` 缓存，切回时刷新数据。
- `tests/`：业务规则测试、浏览器交互回归、截图对比（`compare.mjs`）和真实后端跨端联调（`live.mjs`）。

## 3. 公共骨架搭建要求

### 3.1 后端骨架

- Spring Boot 3.5.6 + MyBatis-Plus 3.5.12 + Spring Security + JWT + Bean Validation + Spring Scheduling；MySQL 8.0.16+。
- 统一响应 `R<T>` 与分页对象 `PageResult<T>`；全局异常处理覆盖业务异常、参数校验异常、JSON 解析异常、权限异常、未登录异常、唯一键冲突与服务器异常，错误响应体 `code` 与 HTTP 状态码一致。
- `SecurityConfig`：关闭 Session、关闭 CSRF、配置 CORS；`/api/auth/register`、`/api/auth/login` 放行；`/api/admin/**` 要求 `ADMIN`；其余接口要求已认证。
- JWT 过滤器：解析 Token 获取用户 ID 与角色，**每次请求校验 `sys_user.status = 1`**，被禁用用户的旧 Token 返回 401（前端统一清 Token 回登录页）；Token 中的用户不存在或无效返回 401。
- 密码使用 BCrypt 加密；所有用户归属校验在 Service 层完成：资源不存在返回 404，存在但不属于当前用户返回 403。
- MyBatis-Plus：配置分页插件；字段使用驼峰映射；`review.daily_key` 为数据库生成列，实体中不要参与 insert/update；需要复杂聚合时使用 Mapper XML 或 `@Select`。
- Jackson 与 JVM 统一时区 `Asia/Shanghai`，日期输出 `yyyy-MM-dd`，时间输出 `yyyy-MM-dd HH:mm:ss`；数据库连接使用 `connectionTimeZone=Asia/Shanghai`，MySQL 服务设置 `time_zone = '+08:00'`。
- 默认监听 `127.0.0.1:18080`；本机配置示例为 `config/application.example.properties`，真实密码通过本机配置或环境变量注入，禁止把真实敏感密钥写入 README。

### 3.2 移动端骨架

- 创建 HBuilderX 可直接打开的 Uniapp Vue 3 工程，配置 `pages.json`、`manifest.json`、底部 TabBar、全局样式与页面路由。
- 完成 `utils/request.js` 封装与 `store/user.js`，打通登录、Token 存储、自动携带、401 拦截、退出清除 Token。
- 建立基础样式变量（主色、优先级颜色、间距、圆角）、通用日期格式化工具、表单校验辅助方法。
- PATCH 局部更新辅助：编辑表单保存时对比初始值，仅提交发生变化或需要显式清空（`null`）的字段，避免误清空未改动字段。
- 环境地址配置：H5 开发默认指向本机 `http://localhost:18080/api`（端口 5174，`strictPort`）；App 真机联调改为电脑局域网 IP，并确保手机与开发机同一网络。`scripts/uni-cli.cjs` 用绝对路径设置 `UNI_INPUT_DIR`，避免 Windows 构建漏复制 `static/`。

### 3.3 PC 前端骨架

- 在 `frontend/` 建立独立 Vue 3.5 + Vite 7 工程，不引用移动端源码、Uniapp 依赖或 `mobile/node_modules`。
- 配置 Vue Router 哈希路由、Pinia、Element Plus 中文配置、统一主题变量与 768px 响应式导航；主页面 `KeepAlive` 缓存，切换时刷新，退出或登录失效时清空缓存。
- 完成 Axios 请求封装：统一响应判定（HTTP 2xx 且 `code === 200`）、Bearer 请求头、401 清理登录态并跳转登录页、旧会话迟到响应隔离、错误提示。
- 实现登录/注册、路由守卫与管理员实时校验；进入管理员页面前请求 `GET /api/users/me`，校验失败只显示重试状态，不读取管理员数据。
- 开发与预览把 `/api` 原样代理到 `http://localhost:18080`；可用 `.env.local` 的 `VITE_API_BASE_URL` 覆盖；默认开发端口 5173，构建输出 `frontend/dist/`。
- 日期字段使用 `YYYY-MM-DD` 字符串，保留“今”标记和截止日期限制；弹层使用 Element Plus 对话框与日期浮层；样式按 750 设计宽度换算 `rem`，超过 480px 回到 375px 基准，保留桌面断点与减少动效偏好。

## 4. 分批次开发计划

以下为实际执行的开发批次与顺序，每批均按“后端 → 前端 → 联调 → 自测”推进。批次 0～8 面向后端 + 移动端，批次 9 为 PC 前端补充工程。

| 批次 | 功能切片 | 后端任务 | 前端任务 | 联调/验收重点 |
| --- | --- | --- | --- | --- |
| 0 | 设计冻结与数据库脚本 | 完成 `schema.sql`、`data.sql`；确认 MySQL 8.0.16+ 可执行；准备管理员与演示账号 | 确认接口契约与移动端工程规划 | 脚本在干净库执行成功；约束、索引、生成列生效 |
| 1 | 公共骨架 + 认证与个人资料 | 统一响应、异常、JWT、CORS、分页配置；A1~A6 接口 | 移动端 request 封装、Pinia 用户状态、P0 登录/注册、P11 个人中心基础 | 注册默认数据、登录、禁用账号登录 403、被禁用账号已有 Token 401 并回登录页、改密后重新登录 |
| 2 | 任务分类 + 任务核心闭环 | C1~C4；T3/T4/T5/T6/T7/T9/T10；提醒记录同步（先生成/维护 `task_reminder`，暂不接通知扫描） | 移动端 P11 分类管理；P2 列表/看板、P3 详情、P4 创建/编辑、状态与优先级操作、状态历史 | 创建→编辑→切换状态→完成→回退；`completeTime` 与状态日志；日期校验；多行文本 ≤2000；分类删除置空；PATCH 局部更新 |
| 3 | 任务查询与日程规划 | T1/T2/T11；S1~S4、T8 | 移动端任务筛选搜索分页、看板三列（忽略状态筛选）；P5 日/周/月与任务安排；P3 关联复盘入口 | 列表筛选一致、看板忽略状态筛选；日程按 `plan_date` 归属；T8 改期校验与提醒记录同步 |
| 4 | 工作台 + 通知中心 + 提醒扫描 | D1（含 `todayReview.summary`）；N1~N5；提醒扫描定时任务与保存后即时触发、原子占用、通知生成 | 移动端 P1 工作台；P6 通知中心与未读角标 | 工作台口径与决议 #6 一致；摘要截取规则；四类提醒触发与一次逾期；任务完成取消待触发；编辑不重发已 SENT 记录 |
| 5 | 复盘管理 | R1~R7（`ReviewBriefVO` 含 `summary`）；每日复盘唯一约束与 409；关联任务校验 | 移动端 P7 列表、P8 编辑、P9 详情；工作台今日复盘入口 | 每日复盘同日重复创建/改期 409；类型字段校验；复盘文本 ≤2000；任务删除后关联置空；R6 无数据返回 null |
| 6 | 数据统计 + 个人设置 | ST1~ST4；P1/P2 | 移动端 P10 数据统计；P11 提醒开关与默认视图设置 | 统计口径与补零一致；趋势日/周/月切换；设置保存与字典值映射；默认视图持久化 |
| 7 | 管理员模块与收尾打磨 | AD1~AD4；禁用账号鉴权验证；管理员权限拦截 | 移动端 P12 用户管理与 P13 独立平台统计、昵称编辑和分类体验收尾 | 非管理员访问 `/api/admin/**` 返回 403；管理员不能禁用自己；禁用后旧 Token 401 且前端清 Token 回登录 |
| 8 | 最终联调回归与交付整理 | 全量回归、异常与边界验证、H5/App 构建验证、JAR 打包 | 移动端全流程回归、Android 基座核心流程、清理产物、阶段审查与交付脚本 | 两条业务闭环可演示；后端 57/57、移动端 47/47；截图、日志、阶段审查表、README 齐全 |
| 9 | 独立 PC 前端与跨端联调 | 复用既有 48 个接口，不新增迁移与依赖 | `frontend/` 独立 Vue 3 + Element Plus 工程：14 页、17 组件、响应式导航、测试与截图对比 | PC `npm test` 12/12、构建通过；28 张整页截图对比；PC + 移动端连真实后端 8/8；补齐根/子工程文档与课程附录 |

### 4.1 关键顺序说明

- 批次 2 必须先实现 `ReminderService.syncForTask`，因为任务创建/编辑/改期/改状态都需要同步 `task_reminder` 记录；通知扫描与 `sys_notification` 生成到批次 4 接入，但提醒状态机和表结构提前定型。
- 批次 4 的通知中心依赖提醒扫描结果，工作台未读角标依赖 N2，先完成后端扫描与 N1/N2，再做页面。
- 复盘详情页的任务标题和“任务详情页关联复盘列表”双向入口在批次 5 接通。
- 管理员模块放最后，但公共骨架阶段即完成 `/api/admin/**` 权限拦截和 JWT 状态校验。
- PC 前端在业务规则和接口稳定后独立搭建，复用移动端页面路径与主题基准；跨端真实联调验证一端操作、另一端可见以及账号禁用会话同步退出。

## 5. 各模块实现要点

### 5.1 认证与用户

- 注册：用户名唯一校验（忽略大小写冲突按数据库排序规则处理），同一事务内写入 `sys_user`、`user_setting`、“学习/工作/生活”三个 `task_category`；重复用户名或并发唯一键冲突返回 409。
- 登录：校验 BCrypt 密码，禁用账号返回 403；返回 Token 与用户信息（不含密码）。
- 鉴权过滤器：解析 Token 后查询用户，校验用户存在且 `status=1`；被禁用账号携带已有 Token 请求返回 **401**；请求上下文保存 userId、role 供 Service 使用。
- 修改密码：校验旧密码以及新旧密码不同，更新 BCrypt 密码；按决议 #3 前端清除 Token 重新登录，不做服务端黑名单。
- 个人资料 PATCH：未传保持原值；`nickname` 传入时不可为 null/空串且长度 1~50（决议 #28）；`avatar=null` 恢复默认头像，非空仅接受静态预设路径（≤255，不做上传接口，决议 #20）；A4 返回 `UserVO`（id、username、昵称、avatar、role、status、createTime）。

### 5.2 任务与分类

- 创建任务固定 `status=TODO`、`priority` 默认 `MEDIUM`；不接受 `status` 入参；创建日志 `NULL → TODO`；同步提醒记录并触发满足条件的即时提醒。
- PATCH 局部更新：先合并现有任务与请求字段，再统一校验日期关系、`reminderDate`、分类归属与字段长度；`title` 不可为空；`categoryId` 必须属于当前用户；日期字段传 `null` 可清空。
- 日期与长度校验（决议 #23/#24）：`deadline >= planDate`；`reminderDate` 与 `deadline` 同时存在时 `reminderDate <= deadline`（PATCH 按合并后结果校验）；新建或修改后的 `reminderDate` 不得早于今日，编辑未修改时保留原值允许通过；`description`、`attentionNotes` 均 ≤2000 字符；不满足返回 400。
- 快捷修改优先级：T6 由 P2 列表/看板任务卡及 P3 详情页优先级标签触发，仅更新 `priority`，不触发提醒同步、不改状态日志。
- 状态变更：目标状态与当前状态相同直接幂等返回；真实变化写日志；进入 DONE 写 `complete_time`、生成 `TASK_DONE` 通知、取消待触发提醒；离开 DONE 清空 `complete_time` 并按状态机恢复可用提醒。`DONE → 未完成 → DONE` 视为新的完成事件，重新写入完成时间并生成一条完成通知。
- 状态日志查询按 `create_time DESC, id DESC`，包含创建日志。
- 分类删除后其下任务 `category_id` 置空；`taskCount` 统计含已完成任务；分类名唯一冲突返回 409；C2/C3 支持 `sortOrder`；分类列表按 `sortOrder, id` 排序。
- 任务看板 T2 忽略 `status` 筛选，前端切换看板时省略该参数，列表视图正常生效，看板固定 TODO / IN_PROGRESS / DONE 三列。
- 删除任务按数据库 4.4 处理：提醒与状态日志级联删除，通知与复盘任务 ID 置空。

### 5.3 提醒状态机与扫描

严格按数据库设计 v0.4.1 第 4.1 节实现，拆为两个组件：

- `ReminderService`：在任务创建/编辑/改期/改状态的事务内计算期望提醒集合并与现有记录对齐。同步时不物理删除记录：不再需要的 `PENDING` 置 `CANCELLED`；`SENT` 保持不重发；`CANCELLED` 重新命中时，`OVERDUE` 可直接恢复，`TODAY/DUE_SOON/CUSTOM` 仅 `remind_date >= 今日` 时恢复；缺少的唯一键插入 `PENDING`。
- `ReminderDispatchService`：负责“原子占用 + 写入通知”。事务内执行条件更新 `status='PENDING' → 'SENT'` 并设置 `notification_id`，影响行数为 1 才插入 `sys_notification`；任务保存后即时触发使用事务提交后事件，避免回滚后误发通知。
- 扫描条件：`TODAY/DUE_SOON/CUSTOM` 取 `remind_date = CURDATE()`；`OVERDUE` 取 `remind_date <= CURDATE()`；同时校验任务未完成、用户开关开启。任务已完成或开关关闭时置 `CANCELLED`。用户 `status=0` 时直接跳过，不生成通知，也不修改 `PENDING`。
- DONE 回退：若因任务完成而取消的 `OVERDUE` 记录满足 `remind_date <= 今日`，恢复为 `PENDING` 并在状态变更事务提交后立即补发一次；已经 `SENT` 的记录不重发，过去日期的 `TODAY/DUE_SOON/CUSTOM` 不补发。
- 定时任务：`@Scheduled(cron = "0 0 8 * * ?", zone = "Asia/Shanghai")`。
- 通知类型映射：`TODAY → TODAY_TASK`、`DUE_SOON → DUE_SOON`、`OVERDUE → OVERDUE`、`CUSTOM → TASK_REMINDER`；`TASK_DONE` 不受提醒开关影响。
- 通知已读：单条幂等，保留首次 `read_time`；全部已读返回 `updatedCount`；任务删除后 `taskId=null` 的通知点击只提示不跳转。

### 5.4 日程、工作台与统计

- 日历按 `plan_date` 归属，`completed` 取该日任务中当前 `status=DONE` 的数量；无 `plan_date` 任务通过 S4 查询。
- 工作台今日完成率按数据库 4.5 公式计算：今日任务集合与今日已完成集合并集去重作为分母；`todayDoneCount` 统计今日 `complete_time` 的全部任务。
- D1 的 `todayReview` 返回 `exists`、`reviewId`、`summary`；`summary` 按固定优先级 lessons→achievements→actual_result→problems→improvement_plan→background→target_result 取第一个非空文本，最多返回 100 字符，原文超长时返回前 99 字符加“…”，全部为空则返回 `null`。
- `complete_time` 与 `create_time` 的“今日/日期范围”查询必须使用左闭右开区间，不能对列使用 `DATE()` 函数。
- 趋势统计按 `complete_time` 分桶并补齐零值；周统计以周一为起始；全部时间参数使用统一时区。
- 删除任务后 `review.task_id` 置空，事项复盘保留为独立复盘。

### 5.5 复盘

- 每日复盘 `task_id` 必须为 NULL（Service 校验；MySQL 外键动作列不支持 CHECK，DAILY 传入 taskId 返回 400）；事项复盘 `title` 必填；DAILY 不使用 `background`、`targetResult`、`taskId`，传入非空返回 400。
- 每日复盘同日唯一：创建冲突、修改 `review_date` 冲突均返回 409，并捕获唯一键异常兜底；前端创建/编辑模式切换日期均调用 R6 预检重复（决议 #28）。
- PATCH 局部更新时合并后校验类型约束；`reviewType` 不可修改。
- 复盘各多行文本字段（`background`、`targetResult`、`actualResult`、`achievements`、`lessons`、`problems`、`improvementPlan`）统一 ≤2000 字符，超长返回 400。
- `ReviewBriefVO` 包含 `summary` 字段，生成规则同 D1，在 R1、T11、ST4 中一并返回。
- R7 关联任务四类列表按接口清单定义的日期范围和去重规则实现，按默认任务排序返回。

### 5.6 移动端交互要点

- 工作台（P1）作为登录后首页，展示统计卡片、今日任务、即将到期、今日复盘摘要（`D1.todayReview.summary`，最多 100 字符）、最新通知、快捷创建入口；右上角消息图标显示未读角标。
- 任务列表（P2）支持列表/看板切换、筛选（状态/优先级/分类/日期）、关键词搜索、分页加载、触底加载、下拉刷新；看板三列可切换状态，忽略状态筛选；首次进入读取 P1 `defaultTaskView`；任务卡优先级标签可点击快捷修改（T6）。
- 任务详情（P3）展示完整字段、注意事项、状态变更历史、关联事项复盘列表；优先级标签可点击快捷修改（T6）；删除、完成等操作二次确认。
- 日程页面（P5）日/周/月视图切换，支持选择任务安排到指定日期或移出日程；改期/未安排通过页内弹层调用 T8 后留在 P5。
- 通知中心（P6）支持未读筛选、分页、单条已读与全部已读；点击任务通知标记已读后跳转任务详情。
- 复盘列表（P7）支持类型/日期/关键词筛选并展示 `summary`；复盘编辑页（P8）可切换每日复盘与事项复盘模式，创建/编辑切换日期均调用 R6 检查重复，冲突 409 引导编辑；复盘详情（P9）展示完整内容与关联任务。
- 个人中心（P11）展示账号信息、修改资料（当前只实现昵称 1~50，头像保留默认，头像选择延后）、修改密码、提醒设置、默认任务视图、分类管理弹层（名称/颜色/`sortOrder`）；管理员分别显示“用户管理”和“平台统计”入口。
- 页面空态、加载态、错误态给出统一提示；网络请求失败可重试；表单提交时按钮防重复点击；任何接口返回 401 时 `request.js` 统一清除 Token、提示并跳转登录页。

### 5.7 PC 前端交互要点

- 复用上述 14 个页面与业务规则、主题和接口契约；桌面端 768px 起使用顶部导航，更窄时在主页面显示底部 TabBar，主页面由 `KeepAlive` 缓存，切回时刷新数据。
- 任务列表、日程、通知、复盘、统计、管理员等页面与移动端保持相同的数据口径和校验提示；Element Plus 对话框、日期浮层和日期“今”标记用于替代移动端弹层与 picker。
- 进入管理员页面前实时请求 `GET /api/users/me` 校验角色；普通用户或校验失败不读取管理员数据，实际访问权限由后端裁决。
- 支持顶部下拉刷新、滚动触底加载、丢掉修改二次确认、日期清除、日程嵌套弹窗、偏好保存与通知跳转等交互。
- 退出或登录失效时清空缓存与登录态；Axios 401 处理和旧会话迟到响应隔离与移动端一致；头像仍使用静态预设，不新增上传。

## 6. 测试与验收清单

### 6.1 后端核心测试点

| 类别 | 必测场景 |
| --- | --- |
| 认证与权限 | 注册成功/用户名重名 409；登录成功/凭证错误 401/禁用 403；未带 Token 401；普通用户访问管理员接口 403；越权访问他人任务/复盘/通知返回 403，不存在资源返回 404；管理员不能禁用自己；禁用用户已有 Token 请求立即返回 401 |
| 分类与通知越权 | 用户访问、修改或删除他人的分类返回 403；用户查询、查看详情、标记已读他人的通知返回 403；通知列表和未读数量只返回当前用户数据 |
| 任务 | 创建默认 MEDIUM/TODO；PATCH 局部更新不清空未传字段，显式 null 正确清空；`deadline < planDate` 400；`reminderDate > deadline` 400；新建/修改后过去 `reminderDate` 400，编辑未改 `reminderDate` 保留原值通过；`description`/`attentionNotes` 超 2000 400；分类属于他人 400；分类删除后任务保留且分类为空；状态幂等不重复日志/通知；完成写入与回退清空 `completeTime`；状态日志含创建记录且排序稳定；T6 仅改优先级 |
| 提醒状态机 | TODAY/DUE_SOON/CUSTOM 仅当天触发；OVERDUE 过期补发一次；已 SENT 记录编辑任务后不重发；日期改走再改回不重复；任务完成取消待触发；重复提交 DONE 不重复通知且不改写完成时间；DONE 回退后再次完成生成新的完成通知和完成时间；DONE 回退后已取消且逾期的 OVERDUE 允许事务提交后即时补发，已 SENT 不重发；禁用账号跳过扫描并保留 PENDING，重新启用后按当前日期规则恢复；开关关闭置 CANCELLED 不补发；多实例/重复扫描不产生重复通知 |
| 删除与关联 | 删除任务级联清理提醒与状态日志；通知任务 ID 置空；事项复盘任务 ID 置空仍保留；删除用户级联行为正常（如测试数据） |
| 复盘 | 每日复盘同日重复创建 409；修改日期冲突 409；DAILY 传 taskId 400；TASK 无标题 400；关联他人任务 400；R6 无数据返回 200 + null；多行文本超 2000 400；R1/T11/ST4 返回 `summary` 且截取/全空为 null 规则正确 |
| 统计与工作台 | 今日任务去重口径与完成率计算；`todayDoneCount` 与 `todayTodoCount` 区分；逾期口径与 ST1 一致；趋势日/周/月分桶与补零；优先级分布固定 4 项；复盘日期分布近 30 天补零；完成时间按时区正确落入当天；D1 `todayReview.summary` 规则正确 |
| 分类与筛选 | 分类列表按 `sortOrder, id` 排序；分类 CRUD 支持 `sortOrder`；T2 列表状态筛选生效、看板视图忽略状态筛选并固定三列 |

当前后端测试 57/57 通过，分布为认证 8、任务 10、日程 7、提醒通知与工作台 9、复盘 8、统计设置 7、管理员 6、跨模块旅程 2。

### 6.2 移动端验收（对照 M-1 ~ M-12）

| 要求 | 验收方式 |
| --- | --- |
| M-1 项目结构 | 检查标准 Uniapp 目录 `mobile/`、页面注册与静态资源引用 |
| M-2 页面数量 | 至少 6 个页面注册到 `pages.json`，实际完成 14 页：登录、工作台、任务、日程、复盘、通知、统计、个人中心与管理员两页 |
| M-3 导航 | 底部 TabBar 5 个入口可正常切换，页面内跳转返回正常 |
| M-4 请求封装 | `utils/request.js` 统一 baseUrl、Token、401 拦截、错误提示 |
| M-5 Token 管理 | 登录存储 Token，退出清除 Token，重启应用保持登录态（按需） |
| M-6 登录页 | 账号密码登录调用 `/api/auth/login`，注册入口可切换 |
| M-7 列表页 | 任务/通知/复盘等列表支持分页、触底加载、下拉刷新 |
| M-8 详情页 | 任务详情、复盘详情展示完整数据 |
| M-9 操作功能 | 删除任务、完成任务、删除复盘等至少 2 个写操作有二次确认 |
| M-10 组件复用 | 自定义组件不少于 2 个，并在多个页面复用 |
| M-11 H5 构建 | H5 能运行并完成构建，README 写明构建命令或 HBuilderX 步骤 |
| M-12 演示验证 | H5 与 App 真机/模拟器至少一端完整走通“任务创建→安排→执行→完成→提醒/通知→复盘→统计”闭环 |

移动端当前 `npm test` 47/47；H5 构建 `mobile/dist/build/h5/`、App 前端资源构建 `mobile/dist/build/app/` 通过；Android 基座已用 HBuilderX 5.39 + MuMu Android 15 完成登录、日程创建、执行、完成、事项复盘、通知和全部已读验证。

### 6.3 多端与构建验证

- PC Web：`npm test` 在 `frontend/` 先构建再用 `playwright-core` 驱动 Chrome 执行 12 项交互测试（设置 `CHROME_PATH` 可指定浏览器）；`npm run build` 输出 `frontend/dist/`；`npm run compare` 在 390×844 与 1280×900 两种视口对比 28 张整页截图（基线为 `mobile/dist/build/h5/`，缺失时跳过）；`frontend/tests/live.mjs` 连真实后端完成 PC + 移动端跨端验证 8/8。
- 移动端 H5：使用 Chrome 设备模拟 390×844 检查主要页面与核心流程，确认跨域请求、登录态与刷新后状态正常；`npm test` 运行页面脚本交互测试与 H5 静态构建校验；`npm run build:h5` 构建产物位于 `dist/build/h5/`。
- 移动端 App：使用 HBuilderX 5.39 + MuMu Android 15 基座验证登录、日程创建、执行、完成、事项复盘、通知与全部已读；检查 rpx 适配、底部安全区；签名 APK/IPA 与 iOS 真机未执行。
- 数据库：在干净数据库执行 `schema.sql` 与 `data.sql`，确认无报错且初始化数据可用；测试使用随机前缀临时账号并在结束后清理，不改动 `demo`、`admin` 等既有账号。
- 清理检查：提交前删除 `target/`、`unpackage/`、`node_modules/`、`dist/` 等构建和依赖产物，保留 lockfile、示例配置和源码。

## 7. 阶段自查与交付物

| 阶段 | 自查内容 | 本项目对应产物/状态 |
| --- | --- | --- |
| P1 选题与需求 | 需求说明、功能清单 | 已完成《TaskFlow-需求规格说明书》《需求分析决议记录》（#1~#34） |
| P2 设计完成 | 架构设计、数据库设计、接口设计、`schema.sql` | 设计文档已完成并对齐（数据库 v0.4.1、接口 v0.3、交互设计说明 14 页）；`sql/schema.sql`、`sql/data.sql` 已产出并在 MySQL 9.3 干净库验证通过 |
| P3 开发中期 | 后端骨架、认证模块、任务核心闭环、移动端工程初始化 | 对应批次 0~2，产出可运行后端与移动端工程，核心任务闭环完成 |
| P4 联调 | PC 前端与移动端页面、核心业务闭环、提醒与复盘、跨端验证 | 对应批次 3~8 及 PC 前端补充：后端 57/57、移动端 47/47、PC 12/12、H5/App 资源构建、PC + 移动端真实后端跨端 8/8 |
| P5 交付整理 | 文档、测试记录、构建验证、清理产物、源码交付包 | 对应批次 8 及 PC 补充收尾：更新 README/附录/交付脚本，生成并核验干净源码 ZIP，排除构建产物与本机密钥 |

### 7.1 开发日志与 AI 使用记录（AI-1 ~ AI-4）

每个批次结束后补充开发日志，至少记录以下内容：

- 本批 AI 参与生成的模块、文件与对应接口编号。
- 人工代码审查发现的问题（逻辑错误、安全校验遗漏、边界日期、口径偏差等）及修改内容。
- 本批新增/修改的测试与验证结果、截图位置。
- 对关键代码设计意图的个人理解（例如提醒状态机、权限过滤器、分页查询封装、双端状态隔离）。
- 遵循分批开发原则：不一次性把完整需求交给 AI 生成整个项目，按批次提交任务并审查结果。

### 7.2 最终交付物清单

1. 后端源代码工程 `backend/`（含 `pom.xml` 与示例配置，无 `target` 等构建产物）。
2. PC Web 前端源代码工程 `frontend/`（含 `package.json`、`package-lock.json`、`index.html`，无 `node_modules`、`dist`、`visual-results`）。
3. Uniapp 移动端源代码工程 `mobile/`（含 `pages.json`、`manifest.json`、`package-lock.json`，无 `unpackage`、`node_modules`、`dist`）。
4. 数据库脚本 `sql/schema.sql`、`sql/data.sql`。
5. 项目根目录及各工程 README（技术栈、启动方式、构建方式、目录结构、功能概览）。
6. 开发日志（含 AI 使用记录、移动端开发记录、PC 前端与跨端验证情况）。
7. 测试记录与 PC / 移动端核心流程测试截图。
8. 打包与交付说明（PC Web、H5、App 构建步骤与设备连接；小程序和签名 APK/IPA 不在交付范围内，按决议 #18 与批次 8 边界执行）。
9. P1～P5 阶段审查记录表（每阶段一份，记录自查结论及整改情况，须本人复核）。

## 8. 风险与应对

| 风险 | 影响 | 应对措施 |
| --- | --- | --- |
| 提醒状态机与定时扫描规则复杂 | 通知重复、漏发、任务回退后异常 | 先实现同步服务与状态枚举，按第 6.1 节测试矩阵逐条验证；扫描使用条件更新原子占用；日志记录任务/用户/提醒 ID 便于排查 |
| 接口与前端字段语义不一致 | 联调返工 | 接口清单 v0.3 为契约，PATCH 局部更新与显式 null 清空规则在请求封装/表单辅助中统一处理；PC 与移动端分别维护但共用同一契约 |
| 时区/日期边界问题 | 今日任务、逾期、完成时间统计偏差 | 统一 `Asia/Shanghai`，日期查询用范围条件；在测试数据中覆盖跨零点与当日完成场景 |
| 单人多任务切换导致进度碎片化 | 核心闭环迟迟不能演示 | 严格按纵向切片推进，每批结束保留可运行状态；加分项延后 |
| App 真机联调环境问题 | 最后打包才发现请求失败或布局错乱 | H5 日常开发，阶段节点做 App 基座/真机验证，提前确认局域网 baseUrl、明文 HTTP 配置与样式适配 |
| PC 与移动端双端规则漂移 | 两端行为不一致 | 共用接口契约与业务规则文档；两端独立测试并定期通过真实后端跨端脚本验证同步行为；可选截图对比监控布局差异 |
| 范围膨胀（积分、拖拽看板等） | 主线延期 | 以需求基线和决议为边界，看板不强制拖拽，自定义 TabBar/骨架屏/离线缓存只作为加分项 |
| 构建产物/依赖误提交 | 不符合交付要求 | 每阶段结束执行清理检查，保留 `.gitignore`，交付脚本核验 ZIP 排除项 |

## 9. 当前完成记录

1. 批次 0 已完成：数据库脚本在 MySQL 9.3 干净库验证通过，演示账号与初始化数据可用。
2. 批次 1 已完成：后端认证与个人资料 A1~A6、移动端 P0/P11 基础与 H5 联调；后续批次在此基础上扩展。
3. 批次 2 已完成：C1~C4、T1~T7、T9~T10、提醒记录同步与移动端 P2/P3/P4 任务页面；后端 18/18、移动端 H5 构建通过。
4. 批次 3 已完成：S1~S4、T8、T11 及移动端 P5 日程、未安排分页与筛选、页内安排/改期/移出、日期预填新建和 P3 关联复盘列表；后端 25/25。
5. 批次 4 已完成：提醒提交后发送与每日扫描、N1~N5、D1 工作台及移动端 P1/P6；后端 34/34、移动端交互与日期工具通过，390×844 真实浏览器联调通过。
6. 批次 5 已完成：R1~R7、移动端 P7~P9 复盘、每日唯一预检与冲突恢复、任务参考、可选关联与双向入口；后端 42/42。
7. 批次 6 已完成：ST1~ST4、设置 P1/P2、移动端 P10 六区块、P11 提醒开关与默认视图、任务页默认视图接入；后端 49/49、移动端 33/33、真实 390×844 联调通过。
8. 批次 7 已完成：AD1～AD4、移动端 P12 用户管理与 P13 独立平台统计、昵称编辑和分类体验收尾；后端 55/55、移动端 47/47、H5 构建及真实移动视口联调通过；本批无头像选择、无数据库迁移及新增依赖。
9. 批次 8 已完成：前 1～7 批自查与全量回归、两条跨模块集成旅程、H5 两闭环、HBuilderX/MuMu Android 基座核心闭环、H5/App 资源与 JAR 构建、五份阶段审查草稿与源码交付脚本；后端 57/57、移动端 47/47。发现并补齐 uni-ui 第五种组件、根忽略规则和示例配置，修正运行旧后端导致新接口 404 的联调环境。采用干净源码 ZIP 排除 target/node_modules/unpackage/dist。
10. 批次 9（PC 前端补充）已完成：`frontend/` 独立 Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios 工程，14 页面、17 组件、768px 响应式导航、实时管理员校验、401 会话序列与 KeepAlive 刷新；PC `npm test` 12/12、构建通过、28 张截图对比通过（最大差异比例 0.41%）；PC + 移动端连真实后端跨端 8/8（0 错误、110 次请求），并完成文档、课程附录与交付脚本更新。详细结果见《TaskFlow-批次8验收记录》和《TaskFlow-打包与交付说明》。签名 APK/IPA、iOS 真机不在交付范围内；本人最终审查仍需本人完成。
