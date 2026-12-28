# TaskFlow 架构设计文档

TaskFlow 采用客户端、后端、数据库的多端架构。PC Web 前端（`frontend/`）和移动端（`mobile/`）各自维护页面与交互，通过同一套 REST API 访问 Spring Boot 后端；后端集中处理身份认证、业务规则和事务，通过 MyBatis-Plus 读写 MySQL。PC 前端是《软件工程综合实践》的独立 Vue 3 + Element Plus 工程，不依赖 Uniapp、HBuilderX 或移动端构建产物；移动端是《软件开发项目实训》的 Uniapp（Vue 3）工程，目标形态为 H5 和 App。两端共享数据库、接口契约、业务规则和主题规范。

当前项目已提供设计文档、数据库脚本、后端工程 `backend/`、PC 前端工程 `frontend/` 与移动端工程 `mobile/`：后端已实现 A1~A6、C1~C4、T1~T11、S1~S4、N1~N5、D1、R1~R7、ST1~ST4、P1~P2、AD1~AD4 共 48 个接口；PC 前端已完成 14 个页面和 17 个组件；移动端已完成 14 个页面和 5 项底部 TabBar。[项目文档导读](README.md) · [PC 前端说明](../frontend/README.md) · [移动端说明](../mobile/README.md)

## 1. 分层结构图

```mermaid
flowchart TD
    subgraph PC["PC Web 前端 · frontend/ · Vue 3 + Element Plus"]
        PCUI["14 个页面与 17 个组件<br/>桌面顶部导航 / 窄屏底部 Tab"]
        PCStore["Pinia<br/>登录态、偏好设置、标签页缓存"]
        PCRequest["10 个 API 模块与 Axios 封装<br/>api/ · utils/request.js"]
        PCUI --> PCRequest
        PCUI --- PCStore
        PCRequest --- PCStore
    end

    subgraph Mobile["移动端 · mobile/ · Uniapp Vue 3"]
        MUI["H5 / App 页面与 uni-ui 组件<br/>14 页 + 5 项底部 TabBar"]
        MStore["Pinia<br/>登录态与个人设置"]
        MRequest["模块 API 与 uni.request 封装<br/>api/ · utils/request.js"]
        MUI --> MRequest
        MUI --- MStore
        MRequest --- MStore
    end

    subgraph Backend["后端层 · backend/ · Spring Boot 3"]
        Security["Spring Security<br/>JWT 鉴权与角色校验"]
        Controller["Controller<br/>接口入口、参数校验与响应"]
        Service["Service<br/>业务规则、数据归属与事务"]
        Mapper["Mapper · MyBatis-Plus<br/>数据查询与写入"]
        Job["Spring Scheduling<br/>每日 08:00 提醒扫描"]
        Security --> Controller
        Controller --> Service
        Service --> Mapper
        Job -->|调用提醒服务| Service
    end

    subgraph Persistence["数据库层"]
        Database[("MySQL 8.0.16+ · InnoDB<br/>业务数据、索引与约束")]
    end

    PCRequest -->|REST API / JSON| Security
    MRequest -->|REST API / JSON| Security
    Mapper -->|JDBC / SQL| Database
```

箭头表示主要调用方向，无箭头的连线表示页面和请求封装共同使用 Pinia 中的状态。两端请求都携带 `Authorization: Bearer <token>`，后端将结果统一封装为 `R<T>` 返回。[开发实施文档 §2、§3](TaskFlow-开发实施文档.md) · [接口清单 §1](TaskFlow-接口契约文档.md)

## 2. 各层职责

### 2.1 PC Web 前端层（`frontend/`）

| 组成 | 职责 |
| --- | --- |
| `src/pages/` 与 `src/components/` | 14 个页面覆盖登录/注册、工作台、任务、日程、通知、复盘、统计、个人中心及管理员用户管理/平台统计；17 个组件复用卡片、弹层、图标、日期和底部导航。768px 起使用桌面导航，窄屏切换为顶部简化导航和底部 Tab。 |
| `src/router/index.js` | Vue Router 哈希路由，页面路径与移动端 `/pages/...` 对应。守卫检查登录状态和管理员角色；进入管理员页面前实时请求 `GET /api/users/me`，不以本地角色作为授权依据。 |
| `src/store/` | 用 Pinia 管理用户、Token 和偏好设置。偏好设置支持合并保存、串行写入、失败回滚和切换账号时重置。 |
| `src/api/` 与 `src/utils/request.js` | 按模块封装接口，使用 Axios 实例、Bearer 请求头、统一响应与错误处理。登录/注册不附带令牌；受保护请求返回 HTTP 401 时清理登录状态并返回登录页，并隔离旧会话的迟到响应。 |
| `src/composables/`、`src/utils/storage.js`、`src/styles/` | 下拉刷新与滚动触底、`localStorage` 读写与降级、主题变量和响应式样式。主页面由 `KeepAlive` 缓存，切回时刷新数据。 |

例如，前端在提交任务前提示明显的表单错误，后端仍按接口契约验证提交的数据。[PC 前端说明](../frontend/README.md) · [交互设计说明](TaskFlow-移动端页面与交互设计说明.md) · [开发实施文档 §2.3、§3.3](TaskFlow-开发实施文档.md)

### 2.2 移动端层（`mobile/`）

| 组成 | 职责 |
| --- | --- |
| `pages/` 与 `components/` | 14 个页面与 PC 端覆盖同一业务范围，使用 `uni-ui` 的弹层、加载、图标等基础组件，以及任务卡片、月历、分类管理、空状态等自定义组件。底部 TabBar 固定为首页、任务、日程、复盘、我的 5 项。 |
| `store/` | 用 Pinia 管理 Token、当前用户、角色及个人设置；设置缓存按账号隔离，退出或 401 时清除。 |
| `api/` 与 `utils/request.js` | 使用 `uni.request` 按模块封装接口，统一配置接口地址、Bearer 请求头、响应解析和 401 清理。登录/注册通过 `auth: false` 避免错误凭证触发登录态失效跳转。 |
| `pages.json`、`manifest.json`、`scripts/uni-cli.cjs` | 注册 14 个页面和 5 项底部 TabBar；配置 Vue 3 / H5 / App；CLI 构建时用绝对路径设置 `UNI_INPUT_DIR`，确保 `static/` 复制到 H5 产物。 |

移动端 H5 与 App 共用同一套 Uniapp 页面和请求封装，H5 / App 的页面生命周期、安全区和网络行为分别验证。[移动端页面与交互设计说明](TaskFlow-移动端页面与交互设计说明.md) · [移动端说明](../mobile/README.md) · [开发实施文档 §2.3、§3.2](TaskFlow-开发实施文档.md)

### 2.3 后端层（`backend/`）

| 组成 | 职责 |
| --- | --- |
| Spring Security 与 JWT 过滤器 | 放行注册和登录入口。对受保护请求校验 JWT 与账号状态，并限制 `/api/admin/**` 由 `ADMIN` 角色访问。每次请求查询账号状态，使禁用账号已有 Token 返回 401。 |
| Controller（控制层） | 定义 REST 接口，接收 DTO，用 Bean Validation 校验请求参数，调用 Service，并返回统一响应。全局异常处理生成相应的错误响应。 |
| Service（业务层） | 校验个人资源归属和跨字段规则。处理任务状态切换、提醒同步、复盘约束与统计口径，并界定多表写入的事务范围。 |
| Mapper（数据访问层） | 通过 MyBatis-Plus 执行增删改查、分页和聚合查询，将数据库记录映射为后端对象；任务状态日志等按现有 JdbcTemplate 方式维护。 |
| Spring Scheduling 与提醒服务 | 每日上海时间 08:00 触发提醒扫描；任务保存、改期和状态变化后在事务提交后按规则即时发送。使用数据库条件更新和行锁防止重复触发。 |

角色权限由入口鉴权控制，资源归属由 Service 校验。管理员使用个人业务接口时也需遵守相同的归属规则。[开发实施文档 §3.1、§5.3](TaskFlow-开发实施文档.md) · [接口清单 §1、§12](TaskFlow-接口契约文档.md)

### 2.4 数据库层（MySQL）

| 数据范围 | 表 | 职责 |
| --- | --- | --- |
| 账号与设置 | `sys_user`、`user_setting` | 保存账号、角色、账号状态及个人提醒和视图设置。 |
| 任务与分类 | `task`、`task_category`、`task_status_log` | 保存任务内容、计划与完成时间、分类以及状态变更历史。 |
| 提醒与通知 | `task_reminder`、`sys_notification` | 保存待触发及已处理的提醒记录，以及用户可查看的站内通知和已读状态。 |
| 复盘 | `review` | 保存每日复盘、事项复盘以及事项复盘可选的任务关联。 |

MySQL 使用主键、外键、唯一索引和检查约束保障数据完整性。例如，`review` 使用生成列 `daily_key` 和唯一索引 `(user_id, daily_key)`，保证同一个用户同一天最多一条每日复盘。PC 前端和移动端写入的都是同一套业务表，因此一端产生的数据可由另一端读取和操作。建表和初始化分别由两份 SQL 脚本提供。[数据库设计草案 §1、§4](TaskFlow-数据库设计草案.md) · [schema.sql](../sql/schema.sql) · [data.sql](../sql/data.sql)

## 3. 跨层调用示例：完成任务

1. 用户在 PC 任务页或移动端任务页确认完成。前端经各自的请求封装提交 `PATCH /api/tasks/{id}/status`，携带 JWT 并请求将状态设为 `DONE`。
2. Spring Security 校验登录状态。Controller 校验请求字段并调用 Service，由 Service 确认任务属于当前用户并检查现有状态。
3. 任务从未完成状态进入 `DONE` 时，Service 通过 Mapper 在事务内更新任务与完成时间、写入状态日志和完成通知，并取消尚未触发的提醒。任务已处于 `DONE` 时，按同一状态的重复请求处理，直接返回当前任务。
4. 后端将更新后的任务包装为 `R<TaskVO>` 返回。前端更新任务状态与完成时间，用户可以在通知中心查看本次完成通知；另一端刷新后也能读取到同一结果。[接口清单 T7](TaskFlow-接口契约文档.md) · [交互设计说明 §6.3](TaskFlow-移动端页面与交互设计说明.md) · [PC 前端说明](../frontend/README.md)

## 4. 双端工程边界

- `backend/`：唯一后端服务，默认 `127.0.0.1:18080`，JAR 文件名沿用 `taskflow-server-0.1.0-SNAPSHOT.jar`。
- `frontend/`：独立 Vue 3.5 + Vite 7 + Element Plus 2 + Pinia 3 + Vue Router 4 + Axios 工程，默认开发端口 5173，`/api` 代理到 18080。
- `mobile/`：Uniapp Vue 3.4 + Vite 5.2 + Pinia 2 + uni-ui 1.5 工程，H5 开发端口 5174，构建产物位于 `dist/build/h5/` 与 `dist/build/app/`。
- 两端不相互引用源码，也不共享 `node_modules`；修改业务规则或页面时需分别更新两端并重新验证。可选截图对比以移动端 H5 构建产物为基线。
