# TaskFlow 技术选型说明

TaskFlow 包含 Spring Boot 后端、独立 Vue 3 PC Web 前端和 Uniapp 移动端。PC 前端面向《软件工程综合实践》的桌面 Web 展示，移动端面向《软件开发项目实训》的 H5 / App 场景；两端通过同一套 REST API 和 MySQL 数据库协作。本文依据已确认的需求及设计文档整理各模块选型的收益、成本与边界，具体依赖版本以各工程清单为准。

当前工作区已落地三类工程：`backend/` 实现全部 48 个接口并通过 57/57 后端测试；`frontend/` 完成 14 个页面、17 个组件，`npm test` 12/12、构建与 28 张截图对比通过；`mobile/` 完成 14 个页面与 5 项底部 TabBar，`npm test` 47/47，H5 / App 资源构建通过，并在 Android 基座完成核心流程验证。[需求规格 §8](TaskFlow-需求规格说明书.md) · [需求决议 #18/#22/#32/#34](TaskFlow-需求分析决议记录.md) · [架构设计](TaskFlow-架构设计文档.md) · [开发实施 §2–3](TaskFlow-开发实施文档.md)

## PC Web 前端（`frontend/`）

### Vue 3.5 与 JavaScript

PC 前端采用 Vue 3.5.25 和 JavaScript（ES Module），组件与响应式机制适合任务筛选、列表/看板切换、日历、表单和统计交互。PC 端需要独立构建与运行，不依赖 Uniapp 或移动端产物；代码组织为 `pages/`、`components/`、`store/`、`api/` 等目录。JavaScript 降低工程配置和上手成本，代价是缺少编译期类型约束，PATCH 请求的字段省略与显式 `null`、枚举值和日期格式依赖接口契约与测试核对。[PC 前端说明](../frontend/README.md) · [开发实施 §3.3](TaskFlow-开发实施文档.md) · [接口契约 §1](TaskFlow-接口契约文档.md)

### Vite 7

PC 前端使用 Vite 7.3（`@vitejs/plugin-vue` 6）提供开发服务、生产构建和 `/api` 代理：开发端口 5173，代理到 `http://localhost:18080`，构建输出 `frontend/dist/`。Node.js 要求为 20.19+ 或 22.12+。Vite 代理只在开发和预览时运行，部署到静态站点时需由反向代理转发 `/api` 或通过 `VITE_API_BASE_URL` 指定可访问的后端地址。[PC 前端说明](../frontend/README.md) · [打包与交付说明](TaskFlow-打包与交付说明.md)

### Element Plus 2 与响应式布局

PC 前端使用 Element Plus 2.14 提供对话框、日期选择、消息提示、表单控件等桌面端组件，同时保留 TaskFlow 现有主题变量、卡片、数字滚动和动效。768px 起使用桌面顶部导航；更窄时在工作台、任务、日程、复盘、我的五个主页面切换顶部简化导航和底部 5 个 Tab。代价是 Element Plus 的主题覆盖与移动端自带主题需要分别维护，原生日期弹层与移动端 uni-ui 的渲染差异不能按逐像素一致验收。[PC 前端说明](../frontend/README.md) · [交互设计 §8–9](TaskFlow-移动端页面与交互设计说明.md)

### Vue Router 4 与 Pinia 3

PC 前端使用 Vue Router 4.6 的哈希路由，页面路径与移动端 `/pages/...` 对应；路由守卫检查登录态和管理员角色，进入管理员页面前实时请求 `GET /api/users/me`。Pinia 3 集中管理用户、Token 和偏好设置，支持合并保存、串行写入、失败回滚、切换账号重置和 `KeepAlive` 页面缓存清理。角色状态只控制界面可见性，最终权限仍由后端裁决。[PC 前端说明](../frontend/README.md) · [架构设计 §2.1](TaskFlow-架构设计文档.md)

### Axios

PC 前端使用 Axios 1.13 封装统一请求层：Bearer Token、HTTP 2xx 且 `code === 200` 的成功判定、返回 `data`、错误归一化，以及受保护请求 401 时清理登录态并返回登录页。登录和注册不附带令牌；过期会话的迟到响应不会影响新会话。代价是跨域直连时需要后端 CORS 允许对应来源，超时、并发 401 和旧会话隔离需要在封装中处理。[PC 前端说明](../frontend/README.md) · [接口契约 §1](TaskFlow-接口契约文档.md)

### playwright-core 与像素对比

PC 前端测试使用 `playwright-core` 驱动本机 Chrome，用 `node --test` 执行固定数据和时间下的交互测试，不登录真实账号、不写数据库。可选截图对比以移动端 H5 构建产物为基线，在 390×844 和 1280×900 两种视口采集 14 个页面并用 pixelmatch 比较。真实后端跨端联调另由 `frontend/tests/live.mjs` 验证 PC 与移动端的双向数据一致性。代价是测试依赖本机 Chrome（可用 `CHROME_PATH` 指定）和移动端 H5 基线目录，且固定示例状态不覆盖所有弹层与数据长度。[PC 前端说明](../frontend/README.md) · [打包与交付说明](TaskFlow-打包与交付说明.md)

## 移动端（`mobile/`）

### Uniapp 与 H5 / App

移动端采用 Uniapp（Vue 3.4.21，Vite 5.2.8，Pinia 2.1.7，uni-ui 1.5.12，Sass 1.77.8），H5 与 App 共用页面、路由、表单和请求代码。14 个页面只需维护一套移动端业务实现，符合单人实训的投入；H5 开发端口 5174，构建产物输出到 `dist/build/h5/`，App 前端资源输出到 `dist/build/app/`。代价是页面生命周期、导航和部分样式受 Uniapp 约束，H5、App 真机的安全区、返回键和网络行为仍需分别验证；小程序不在当前目标范围。[交互设计 §2–3、§11.2](TaskFlow-移动端页面与交互设计说明.md) · [移动端说明](../mobile/README.md)

### uni-ui

表单、日期选择、弹层、搜索、加载和未读角标在多个页面重复使用，uni-ui 提供统一的交互反馈，减少移动端基础控件维护成本。当前实际使用 `uni-popup`、`uni-load-more` 等 5 类组件；月历、任务卡片和统计趋势仍由自定义组件实现。代价是组件样式与行为存在定制边界，日期选择、固定底部操作和弹层叠放需要在目标端检查。[移动端说明](../mobile/README.md) · [交互设计 §9](TaskFlow-移动端页面与交互设计说明.md)

### Pinia

移动端 Token、当前用户、角色及默认任务视图集中存放在 Pinia，设置缓存按账号隔离，退出、改密成功和受保护请求返回 401 时同步清理，避免页面各自维护登录态。内存状态重启会丢失，因此通过 `uni.setStorageSync` 恢复 `taskflow_token`、`taskflow_user` 和 `taskflow_settings`。[移动端说明](../mobile/README.md) · [开发实施 §3.2](TaskFlow-开发实施文档.md)

### `uni.request`

移动端通过 `uni.request` 让 H5 与 App 共用请求入口，`utils/request.js` 负责接口地址、Bearer Token、响应解析、401 清理和错误 Toast，页面只调用模块 API。登录/注册使用 `auth: false` 隔离业务错误；受保护接口 401 在跳转 `complete` 后提示。代价是并发 401、旧响应隔离和 App 真机地址配置需要封装承担；H5 受浏览器 CORS 约束，App 真机需局域网可达的后端地址。[移动端说明](../mobile/README.md) · [接口契约 §1](TaskFlow-接口契约文档.md)

### HBuilderX 与 CLI 构建

移动端工程采用根目录式结构，可用 HBuilderX 5.39 直接导入 `mobile/` 运行 H5 或 App，也可通过 `npm run dev:h5`、`npm run build:h5`、`npm run dev:app`、`npm run build:app` 调用 Uni CLI。`scripts/uni-cli.cjs` 用绝对路径设置 `UNI_INPUT_DIR`，避免 Windows 生产构建漏复制 `static/`。代价是 App 发行仍依赖 HBuilderX 编译器、DCloud 账号和签名证书；本轮只完成 Android 调试基座核心流程，签名 APK/IPA 与 iOS 真机未执行。[移动端说明](../mobile/README.md) · [打包与交付说明](TaskFlow-打包与交付说明.md)

## 后端与接口（`backend/`）

### Java 与 Spring Boot 3

Spring Boot 3.5.6 将 Web API、安全、校验和定时任务放在一个 Java 工程中，`Controller → Service → Mapper` 职责清晰，便于在同一 Service 事务中完成任务状态、状态日志、提醒和通知更新。Java 版本要求 17+，工程实际使用 Java 21 与 MySQL 9.3 完成验证。代价是需对齐 Jakarta 校验、Security 和 MyBatis-Plus 的 Boot 3 版本。[后端说明](../backend/README.md) · [架构设计 §2.3](TaskFlow-架构设计文档.md)

### Maven

后端以 `backend/pom.xml` 声明并统一解析 Spring Boot、MySQL 驱动、JJWT、MyBatis-Plus 和测试依赖；默认产物为 `backend/target/taskflow-server-0.1.0-SNAPSHOT.jar`。构建入口统一为 `mvn test`、`mvn clean package`。代价是首次构建需要可用的依赖源，离线环境需使用本地仓库或镜像。[后端说明](../backend/README.md) · [打包与交付说明](TaskFlow-打包与交付说明.md)

### MyBatis-Plus

任务、分类、通知、复盘等模块有常见 CRUD 和分页需求，MyBatis-Plus 3.5.12 减少重复 Mapper 代码；统计趋势、优先级分布等聚合查询仍按明确 SQL 维护，便于核对口径。分页插件、实体映射和生成列 `daily_key` 需从实体写入中排除。部分状态日志和跨模块操作沿用 JdbcTemplate 实现。[后端说明](../backend/README.md) · [架构设计 §2.3](TaskFlow-架构设计文档.md)

### Spring Security、JWT 与 BCrypt

Spring Security 集中处理公开接口、登录校验和管理员权限：注册和登录公开，`/api/admin/**` 仅 `ADMIN` 可访问，Service 继续校验个人资源归属。JWT 使用 JJWT 0.12.6 + HS256，默认 7 天（604800 秒），密钥和有效期可通过环境变量覆盖；认证过滤器每次请求查询账号存在且 `status = 1`，因此禁用账号已有 Token 返回 401、登录返回 403。密码使用 `BCryptPasswordEncoder` 默认工作因子 10。按决议 #3 不维护服务端 Token 黑名单，退出和改密只清理客户端登录态。[后端说明](../backend/README.md) · [接口契约 §1、§3](TaskFlow-接口契约文档.md)

### Bean Validation、Spring Scheduling 与 CORS

DTO 使用 Bean Validation 处理必填、长度和格式，涉及持久状态或跨字段的规则由 Service 执行（例如 PATCH 合并后的日期关系、每日复盘唯一性）。提醒由 Spring Scheduling 每日上海时间 08:00 扫描，并在任务保存、改期和状态变更后按规则即时发送；通过任务行锁、设置行锁顺序和数据库条件更新防止重复与回滚。CORS 默认允许任意来源模式便于双端开发联调，可通过 `TASKFLOW_CORS_ALLOWED_ORIGIN_PATTERNS` 收紧。[后端说明](../backend/README.md) · [数据库设计 §4.1](TaskFlow-数据库设计草案.md) · [需求决议 #29–31](TaskFlow-需求分析决议记录.md)

### REST、JSON 与 Jackson

REST + JSON 让 PC 前端和移动端共用 48 个接口契约，HTTP 状态码、`R<T>` 和分页结构提供统一的错误与列表处理。Jackson 在服务端集中处理日期时间序列化，统一 `Asia/Shanghai` 时区与 `YYYY-MM-DD` 日期格式。代价是两端都必须区分 HTTP 状态与业务码，并约定 PATCH 空值语义。[接口契约 §1、§13](TaskFlow-接口契约文档.md) · [后端说明](../backend/README.md)

## 数据库

### MySQL 8.0.16+ 与 InnoDB

账号、任务、分类、提醒与复盘之间存在明确关系约束，InnoDB 的事务、外键、唯一索引适合保持状态、日志与通知一致，并支持按用户、日期聚合统计。生成列 `daily_key` 配合唯一索引约束每日复盘一人一天一条；分类删除后任务 `category_id` 置空。`8.0.16+` 为设计下限，项目在 MySQL 9.3 干净库完成验证。PC 端与移动端共用这些业务表。[数据库设计 v0.4.1](TaskFlow-数据库设计草案.md) · [schema.sql](../sql/schema.sql) · [文档导读 §6](README.md)

## 已落实配置与验证范围

后端已确定 Java 17+、Spring Boot 3.5.6、MyBatis-Plus 3.5.12、MySQL 驱动、JJWT 0.12.6、BCrypt 工作因子 10，全部 48 个接口通过 57/57 测试。PC 前端已确定 Vue 3.5.25、Vite 7.3、Element Plus 2.14、Pinia 3.0.4、Vue Router 4.6.3、Axios 1.13.2，开发端口 5173，构建产物 `frontend/dist/`；交互测试 12/12、28 页截图对比与 PC + 移动端真实联调 8/8 通过。移动端已确定 Uniapp Vue 3.4.21、Vite 5.2.8、Pinia 2.1.7、uni-ui 1.5.12、Sass 1.77.8，H5 开发端口 5174，测试 47/47，H5 / App 资源构建通过，Android 基座核心流程已验证；签名 APK/IPA、iOS 真机与微信小程序不在当前已验范围。[开发实施 §2–3、§6–7](TaskFlow-开发实施文档.md) · [文档导读 §6](README.md)
