# TaskFlow 接口契约文档

> 版本：草案 v0.3（2026-12-15 对齐修订）
> 依据：《TaskFlow-需求规格说明书.md》《TaskFlow-需求分析决议记录.md》《TaskFlow-数据库设计草案.md》（v0.4.1）《TaskFlow-移动端页面与交互设计说明.md》
> 共 48 个接口，其中基础必需约 40 个；全部接口均落在需求基线功能范围内。
> 修订说明：v0.3 按设计对齐补充决议 #22~#31 修订，统一提醒日期校验、多行文本上限、摘要字段、快捷改优先级、禁用账号 Token 状态码、个人资料/分类接口细节及完成通知与提醒扫描边界。
> 契约核对修订：对齐改密校验与通知交互，明确摘要总长度、任务编辑字段限制及看板筛选行为，修复表格格式。

## 1. 通用约定

| 项目 | 约定 |
| --- | --- |
| 基础路径 | `/api` |
| 数据格式 | JSON；日期 `yyyy-MM-dd`，时间 `yyyy-MM-dd HH:mm:ss`；统一时区 `Asia/Shanghai` |
| 参数位置与标记 | 路径中的 `{id}` 为路径参数；GET 筛选与分页参数放在查询字符串中；POST、PUT、PATCH 的业务字段使用 JSON 请求体，设置 `Content-Type: application/json`；标记 `*` 表示必填，`?` 表示可省略 |
| 认证方式 | 请求头 `Authorization: Bearer <token>`（JWT） |
| 角色 | `USER` 普通用户、`ADMIN` 管理员；“登录”表示已认证用户（含管理员） |
| 统一响应 | 成功：`{ "code": 200, "message": "success", "data": ... }`；失败：`{ "code": <HTTP状态码>, "message": "错误说明", "data": null }` |
| HTTP 状态码 | 200 成功；400 参数校验失败或业务参数错误；401 未登录、Token 失效、登录凭证错误，或被禁用账号携带已有 Token 发起请求；403 登录时账号已禁用、无权限或访问他人数据；404 资源不存在；409 业务冲突（用户名/分类重名、每日复盘重复）；500 服务器异常。响应体 `code` 与 HTTP 状态码保持一致 |
| 分页请求 | `page` 默认 1，`pageSize` 默认 10（最大 50）；非法值返回 400 |
| 分页响应 | `data: { "records": [], "total": 0, "page": 1, "pageSize": 10 }` |
| 稳定排序 | 按时间倒序的列表统一追加 `id DESC` 作为次级排序，保证分页结果稳定 |
| 数据权限 | 路径定位的资源不存在返回 404，存在但不属于当前用户返回 403；所有个人数据查询限定当前用户，访问与修改在 Service 层校验归属关系。请求体引用的分类或任务不合法时，按 §4.1、§8.1 返回 400 |
| 局部更新 | 标注为 PATCH 的接口均为局部更新：请求中未出现的字段保持原值，显式传 `null` 表示清空该可空字段；非可空字段传 `null` 或非法值返回 400 |
| 枚举校验 | `priority`、`status`、`reviewType`、`dateField`、`dimension` 等枚举字段传入非约定值一律返回 400 |
| 日期关系 | 同时存在 `planDate` 与 `deadline` 时必须满足 `deadline >= planDate`；同时存在 `reminderDate` 与 `deadline` 时必须满足 `reminderDate <= deadline`（含 PATCH 合并后）；`reminderDate` 新建或修改后不得早于今日（编辑未修改该字段时保留原值允许）；不满足均返回 400 |
| 字段长度统一要求 | `username` 4~20 位字母数字下划线；`password` 6~20 位；`nickname` ≤50；`avatar` ≤255；分类 `name` 1~50；`color` ≤20；任务/复盘 `title` ≤200；任务 `description`、`attentionNotes` 及复盘各多行文本字段各 ≤2000 字符 |

## 2. 枚举与主要 VO

- `priority`：`URGENT` / `HIGH` / `MEDIUM` / `LOW`（优先级权重从高到低）
- `status`：`TODO` / `IN_PROGRESS` / `DONE`
- `reviewType`：`DAILY` / `TASK`
- `notification.type`：`TODAY_TASK` / `DUE_SOON` / `OVERDUE` / `TASK_REMINDER` / `TASK_DONE`
- `TaskVO`：`id, categoryId, categoryName, title, description, attentionNotes, priority, status, planDate, deadline, reminderDate, completeTime, createTime, updateTime`
- `CategoryVO`：`id, name, color, sortOrder, taskCount`
- `NotificationVO`：`id, taskId, type, title, content, isRead, readTime, createTime`
- `StatusLogVO`：`id, fromStatus, toStatus, createTime`

## 3. 认证与个人资料（6）

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| A1 | POST | `/api/auth/register` | 公开 | `{username*, password*, nickname?}` | `{id, username, nickname, role}` | 用户名 4~20 位字母数字下划线且唯一，重复返回 409；密码长度为六到二十位；昵称 ≤50。注册用户角色固定 `USER`、状态正常；同一事务内创建默认设置与“学习/工作/生活”分类 |
| A2 | POST | `/api/auth/login` | 公开 | `{username*, password*}` | `{token, user:{id, username, nickname, avatar, role}}` | 用户名或密码错误返回 401；禁用账号返回 403 并提示 |
| A3 | POST | `/api/auth/logout` | 登录 | 无 | `null` | 后端返回成功即可，前端清除 Token（不做服务端黑名单） |
| A4 | GET | `/api/users/me` | 登录 | 无 | `UserVO`（不含 password） | 个人资料查看；返回 `id, username, nickname, avatar, role, status, createTime`，注册时间供个人中心展示 |
| A5 | PATCH | `/api/users/me` | 登录 | `{nickname?, avatar?}` | `UserVO` | 局部更新：未传字段保持原值；`nickname` 传入时不可为 `null` 或空白，长度 1~50；`avatar` 传 `null` 清空（恢复默认头像），非空时仅允许静态预设头像路径且 ≤255（不提供头像上传接口） |
| A6 | PUT | `/api/users/me/password` | 登录 | `{oldPassword*, newPassword*}` | `null` | 旧密码错误返回 400；新密码长度为六到二十位，且须与旧密码不同，否则返回 400；成功后前端清除 Token 重新登录（旧 Token 处理按决议 #3，不做服务端黑名单） |

## 4. 任务管理（11）

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| T1 | GET | `/api/tasks` | 登录 | 分页 + `status? priority? categoryId? keyword? dateField? startDate? endDate?` | `PageResult<TaskVO>` | 列表视图。`keyword` 匹配标题或描述；`dateField` 取 `plan/deadline/reminder`，`startDate`/`endDate` 为闭区间且可只传一端；仅传日期参数未传 `dateField` 或 `startDate > endDate` 返回 400。默认排序：优先级权重降序、截止日期升序（空值排后）、创建时间降序、`id` 降序 |
| T2 | GET | `/api/tasks/board` | 登录 | `keyword? priority? categoryId? dateField? startDate? endDate? limit?` | `{TODO:[TaskVO], IN_PROGRESS:[TaskVO], DONE:[TaskVO], counts:{TODO,IN_PROGRESS,DONE}}` | 看板视图，三列分组；前端切换看板时省略 `status`，后端收到该参数时忽略其筛选作用，三列固定展示全部状态，其余筛选同 T1。`limit` 为每列返回上限，整数 1~200，默认 100，非法值返回 400；`counts` 分别为各状态下的任务总数，不受 `limit` 影响 |
| T3 | POST | `/api/tasks` | 登录 | 任务创建字段（见 4.1） | `TaskVO` | 创建任务固定 `status=TODO`，`priority` 未传默认 `MEDIUM`；不接受 `status` 字段（传入返回 400）；写入创建日志 `NULL → TODO`、同步提醒记录并触发满足条件的当日/逾期提醒 |
| T4 | GET | `/api/tasks/{id}` | 登录 | 无 | `TaskVO` | 任务详情 |
| T5 | PATCH | `/api/tasks/{id}` | 登录 | 任务编辑字段（见 4.1，局部更新，不含 `status`） | `TaskVO` | 局部更新任务内容；未传字段保持原值，显式 `null` 清空可空字段；合并后校验日期约束与字段长度；传入 `status` 返回 400。日期变更时在事务内同步提醒记录，保存事务提交后即时触发满足条件的当日/逾期提醒 |
| T6 | PATCH | `/api/tasks/{id}/priority` | 登录 | `{priority*}` | `TaskVO` | 快捷修改优先级，供任务列表（P2）与任务详情（P3）快捷入口使用；枚举非法返回 400 |
| T7 | PATCH | `/api/tasks/{id}/status` | 登录 | `{status*}` | `TaskVO` | 状态可任意切换。目标状态与当前状态相同时幂等返回当前任务，不写日志、不重复发完成通知、不改写 `completeTime`。真实变更时写状态日志：变为 `DONE` 写入 `completeTime`（当前时间）、生成 `TASK_DONE` 通知、未触发提醒置 `CANCELLED`；离开 `DONE` 清空 `completeTime` 并同步恢复可用提醒。`DONE → 未完成 → DONE` 视为新的完成事件，重新写入完成时间并生成一条完成通知；若回退恢复了已逾期且尚未发送的 `OVERDUE` 提醒，事务提交后立即补发，已 `SENT` 的记录不重发 |
| T8 | PATCH | `/api/tasks/{id}/plan-date` | 登录 | `{planDate: "yyyy-MM-dd" 或 null}`（字段必须出现） | `TaskVO` | 从日程页把任务安排到指定日期或移出日程；字段缺失返回 400；存在 `deadline` 且新 `planDate > deadline` 返回 400；同步提醒记录并触发当日到期提醒 |
| T9 | DELETE | `/api/tasks/{id}` | 登录 | 无 | `null` | 级联删除提醒与状态日志；关联通知、复盘的任务 ID 置空（通知与事项复盘保留） |
| T10 | GET | `/api/tasks/{id}/status-logs` | 登录 | 无 | `List<StatusLogVO>` | 状态变更历史（含创建时 `NULL → TODO` 记录），按 `createTime DESC, id DESC` 排序 |
| T11 | GET | `/api/tasks/{id}/reviews` | 登录 | 无 | `List<ReviewBriefVO>` | 该任务关联的事项复盘（`reviewType=TASK`），按创建时间倒序、`id` 倒序；校验任务归属当前用户 |

### 4.1 任务创建/编辑字段

| 字段 | 类型 | 必填 | 校验与说明 |
| --- | --- | --- | --- |
| title | String | 创建必填；编辑传入时必填 | 1~200 字符，不可为空白或 `null` |
| description | String | 否 | 多行文本，≤2000 字符；编辑传 `null` 清空 |
| attentionNotes | String | 否 | 多行文本，≤2000 字符，与描述分开保存；编辑传 `null` 清空 |
| categoryId | Long | 否 | 必须是当前用户的分类，否则返回 400；编辑传 `null` 清空分类 |
| priority | String | 否 | 默认 `MEDIUM`；枚举 `URGENT/HIGH/MEDIUM/LOW`；不可为 `null` |
| planDate | Date | 否 | `yyyy-MM-dd`；编辑传 `null` 清空计划日期 |
| deadline | Date | 否 | `yyyy-MM-dd`；与 `planDate` 同时存在（含 PATCH 合并后）需满足 `deadline >= planDate`，否则 400；传 `null` 清空 |
| reminderDate | Date | 否 | `yyyy-MM-dd`；新建或修改后不得早于今日，否则 400（编辑未修改该字段时保留原值）；与 `deadline` 同时存在时必须满足 `reminderDate <= deadline`（含 PATCH 合并后），否则 400；传 `null` 清空 |

说明：`status` 不在创建/编辑字段中，创建固定为 `TODO`，后续仅通过 T7 修改；T3/T5 提供 `status` 均返回 400。编辑接口为局部更新语义（PATCH），未传字段保持原值。

## 5. 任务分类（4）

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| C1 | GET | `/api/categories` | 登录 | 无 | `[CategoryVO]` | 当前用户分类列表，按 `sortOrder`、`id` 升序；`taskCount` 为该分类下全部任务数量（含已完成） |
| C2 | POST | `/api/categories` | 登录 | `{name*, color?, sortOrder?}` | `CategoryVO` | 分类名 1~50，同一用户唯一（忽略大小写），重复返回 409；`color` ≤20；`sortOrder` 默认 0 |
| C3 | PATCH | `/api/categories/{id}` | 登录 | `{name?, color?, sortOrder?}` | `CategoryVO` | 局部更新：未传字段保持原值；`color` 传 `null` 清空；`name` 传入时 1~50 且不可为空白，重名校验排除自身，重复返回 409 |
| C4 | DELETE | `/api/categories/{id}` | 登录 | 无 | `null` | 删除后其下任务 `categoryId` 置空，任务保留 |

## 6. 日程规划（4）

> 批次 3 阶段交付约定：S1～S4、T8、T11 已实现。T8 本批在事务内同步提醒记录；本契约所述提交后即时触发、实际发送与定时扫描统一在批次 4 接通。T11 返回真实数据，前端复盘创建及详情在批次 5 开放。

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| S1 | GET | `/api/schedule/month` | 登录 | `year*, month*` | `[{date, total, completed}]` | 月视图每日任务分布（`month` 1~12）；仅返回有任务的日期，按 `plan_date` 归属，日期升序；`total` 为该日任务数，`completed` 为该日任务中当前 `status=DONE` 的数量 |
| S2 | GET | `/api/schedule/week` | 登录 | `startDate*` | 同 S1（7 天范围） | 周视图：`startDate` 起连续 7 天；口径同 S1，日期升序，仅返回有任务的日期 |
| S3 | GET | `/api/schedule/day` | 登录 | `date*` | `{date, total, completed, tasks:[TaskVO]}` | 日视图，返回 `plan_date = date` 的任务，按默认任务排序；`total`/`completed` 口径同 S1 |
| S4 | GET | `/api/schedule/unscheduled` | 登录 | 分页 + `status?` | `PageResult<TaskVO>` | 未设置 `plan_date` 的任务（“未安排”列表），默认任务排序 |

## 7. 通知中心（5）

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| N1 | GET | `/api/notifications` | 登录 | 分页 + `isRead?` | `PageResult<NotificationVO>` | 按创建时间倒序、`id` 倒序 |
| N2 | GET | `/api/notifications/unread-count` | 登录 | 无 | `{count}` | 供首页消息角标使用 |
| N3 | GET | `/api/notifications/{id}` | 登录 | 无 | `NotificationVO` | 通知详情，不自动已读；任务删除后 `taskId` 为 `null` |
| N4 | PUT | `/api/notifications/{id}/read` | 登录 | 无 | `null` | 单条标记已读，幂等；首次标记写入 `read_time`，已读记录保留原 `read_time` |
| N5 | PUT | `/api/notifications/read-all` | 登录 | 无 | `{updatedCount}` | 当前用户全部未读标记已读并写入 `read_time`，返回本次更新条数 |

说明：前端点击未读通知时先调用 N4 标记已读；若 `taskId` 不为 `null`，点击通知主体跳转任务详情；若为 `null`（任务已删除），打开 N3 通知详情弹层并提示任务已删除。点击独立的“详情”入口始终打开详情弹层，关联任务存在时可在弹层中点击“查看任务”。

## 8. 复盘管理（7）

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| R1 | GET | `/api/reviews` | 登录 | 分页 + `reviewType? startDate? endDate? keyword?` | `PageResult<ReviewBriefVO>` | 按 `reviewDate` 倒序、`createTime` 倒序、`id` 倒序；`startDate`/`endDate` 对 `review_date` 闭区间过滤，`startDate > endDate` 返回 400；`keyword` 匹配标题、背景、目标结果、实际结果、做得好的地方、存在的问题、经验总结、改进计划 |
| R2 | POST | `/api/reviews` | 登录 | 复盘字段（见 8.1） | `ReviewDetailVO` | 每日复盘同一用户同一日期重复创建返回 409；类型相关字段按 8.1 校验 |
| R3 | GET | `/api/reviews/{id}` | 登录 | 无 | `ReviewDetailVO` | 复盘详情；含关联任务的 `id/title`（若已关联且任务未删除，已删除则均为 `null`） |
| R4 | PATCH | `/api/reviews/{id}` | 登录 | 复盘字段（见 8.1，局部更新，`reviewType` 不可修改） | `ReviewDetailVO` | 局部更新：未传字段保持原值，显式 `null` 清空可空的文本/关联字段；`reviewType` 传入不同值返回 400；合并后按 8.1 校验；每日复盘修改 `reviewDate` 撞到已有记录返回 409 |
| R5 | DELETE | `/api/reviews/{id}` | 登录 | 无 | `null` | 删除复盘 |
| R6 | GET | `/api/reviews/daily` | 登录 | `date*` | `ReviewDetailVO` 或 `null` | 查询某日每日复盘；存在返回详情，不存在返回 HTTP 200 且 `data: null`（不返回 404） |
| R7 | GET | `/api/reviews/daily/related-tasks` | 登录 | `date*` | `{planned:[TaskVO], completed:[TaskVO], unfinished:[TaskVO], createdToday:[TaskVO]}` | 辅助每日复盘：`planned` 为 `plan_date = date`；`completed` 为 `complete_time` 落在 `[date 00:00:00, date+1天 00:00:00)`；`unfinished` 为 `plan_date = date` 且 `status != DONE`；`createdToday` 为 `create_time` 落在 `[date 00:00:00, date+1天 00:00:00)`；各列表内部去重并按默认任务排序 |

### 8.1 复盘字段

| 字段 | 每日复盘（DAILY） | 事项复盘（TASK） | 说明 |
| --- | --- | --- | --- |
| reviewType | 必填 `DAILY` | 必填 `TASK` | 创建后不可修改；PATCH 传入不同值返回 400 |
| reviewDate | 必填 | 必填 | 复盘日期 `yyyy-MM-dd`；PATCH 传入时不可为 `null` |
| title | 否（≤200） | 必填（1~200） | 每日复盘不填时列表展示为“yyyy-MM-dd 每日复盘”；TASK 合并后为空返回 400 |
| taskId | 不使用 | 否 | 必须属于当前用户且存在，否则返回 400；可不关联（`null`）；DAILY 传入非 `null` 返回 400 |
| achievements | 否（今日完成，≤2000） | 否（做得好的地方，≤2000） | 对应 `review.achievements` |
| actualResult | 否（未完成事项，≤2000） | 否（实际结果，≤2000） | 对应 `review.actual_result` |
| problems | 否（遇到的问题，≤2000） | 否（存在的问题，≤2000） | 对应 `review.problems` |
| lessons | 否（今日收获，≤2000） | 否（经验总结，≤2000） | 对应 `review.lessons` |
| improvementPlan | 否（改进方向，≤2000） | 否（改进计划，≤2000） | 对应 `review.improvement_plan` |
| background | 不使用 | 否（事件背景，≤2000） | 仅事项复盘；DAILY 传入非空返回 400 |
| targetResult | 不使用 | 否（目标结果，≤2000） | 仅事项复盘；DAILY 传入非空返回 400 |

`ReviewBriefVO`：`id, reviewType, title, summary, reviewDate, taskId, taskTitle, createTime, updateTime`
`ReviewDetailVO`：BriefVO + 上述全部内容字段

`summary` 摘要生成规则：按固定优先级取第一个非空文本，优先级对应响应字段 `lessons` → `achievements` → `actualResult` → `problems` → `improvementPlan` → `background` → `targetResult`。原文不超过 100 字符时完整返回，超过时返回前 99 字符加“…”（总长最多 100 字符），全部为空时为 `null`。R1、T11、ST4 返回的 BriefVO 均包含该字段，D1 的 `todayReview.summary` 使用同一规则。

## 9. 工作台（1）

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| D1 | GET | `/api/dashboard/summary` | 登录 | 无 | 见下方结构 | 一次聚合工作台所需数据，减少请求次数 |

```json
{
  "todayTodoCount": 3,
  "todayDoneCount": 2,
  "overdueCount": 1,
  "todayCompletionRate": 40.0,
  "todayTasks": [],
  "upcomingTasks": [],
  "todayReview": { "exists": false, "reviewId": null, "summary": null },
  "unreadNotificationCount": 2,
  "latestNotifications": []
}
```

- 今日任务集合：`planDate = 今日` 或 `deadline = 今日`，按任务去重；`todayTasks` 返回该集合的 `TaskVO` 列表，按默认任务排序。
- `todayTodoCount`：今日任务集合中 `status != DONE` 的数量。
- `todayDoneCount`：`complete_time` 落在今日的全部任务数量（不要求 `plan_date` 为今日）。
- `overdueCount`：`deadline < 今日` 且 `status != DONE` 的任务数量（与 ST1 口径一致）。
- `todayCompletionRate`：今日已完成数 ÷（今日任务集合 ∪ 今日已完成任务）的并集去重数量 ×100，保留一位小数（0~100），分母为 0 时返回 0.0。
- `upcomingTasks`：未完成且 `deadline >= 今日` 的任务，按 `deadline` 升序、优先级权重降序取前 5 条（不含已逾期任务）。
- `todayReview`：查询当前用户今日的每日复盘；存在时返回 `reviewId` 与 `summary`（按 `ReviewBriefVO` 摘要规则生成，最多 100 字符），不存在时 `exists=false`、`reviewId=null`、`summary=null`。
- `unreadNotificationCount`：当前用户未读通知数量。
- `latestNotifications`：最新 3 条通知（`NotificationVO`），按创建时间倒序、`id` 倒序。

## 10. 数据统计（4）

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| ST1 | GET | `/api/statistics/overview` | 登录 | 无 | `{totalCount, doneCount, todoCount, inProgressCount, overdueCount, completionRate}` | 全部任务总览；`doneCount` 为 `status=DONE`，`overdueCount` 为 `deadline < 今日` 且非 `DONE`；`completionRate = doneCount / totalCount ×100`，保留一位小数（0~100），`totalCount=0` 时为 0.0 |
| ST2 | GET | `/api/statistics/task-trend` | 登录 | `dimension?`（`day` / `week` / `month`，默认 `day`） | `[{period, startDate, endDate, completedCount}]` | 按 `complete_time` 统计，返回结果按时间升序并补齐零值桶：`day` 为近 7 天（含今日，`period=yyyy-MM-dd`）；`week` 为近 8 周（含本周，周一为起始，`period=yyyy-Www`）；`month` 为近 6 个月（含本月，`period=yyyy-MM`） |
| ST3 | GET | `/api/statistics/priority-distribution` | 登录 | 无 | `[{priority, count}]` | 当前用户全部任务按优先级分组计数；固定返回 4 项（`URGENT/HIGH/MEDIUM/LOW`），无任务时 `count=0` |
| ST4 | GET | `/api/statistics/reviews` | 登录 | 无 | `{totalCount, dailyCount, taskCount, recentReviews:[ReviewBriefVO], dateDistribution:[{date, count}]}` | 复盘统计；`recentReviews` 按 `reviewDate` 倒序取最多 5 条；`dateDistribution` 为近 30 天（含今日）的每日复盘（`DAILY`）按 `review_date` 数量，按日期升序补齐 30 条零值 |

批次 6 明确：ST2 的周编号采用 ISO 周年，`startDate/endDate` 表示完整周期的首日／末日（含），SQL 时间查询采用左闭右开区间。ST4 同日期记录按 `createTime`、`id` 倒序。

## 11. 个人中心设置（2）

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| P1 | GET | `/api/settings` | 登录 | 无 | 设置对象 | 获取个人设置；布尔字段返回 `true/false`（对应数据库 1/0） |
| P2 | PATCH | `/api/settings` | 登录 | 设置字段（可选部分字段） | 更新后的设置对象 | 局部更新：未传字段保持原值；仅允许设置 5 项，传入其他字段返回 400；关闭提醒开关后，扫描/保存时对应未触发 `PENDING` 提醒置为 `CANCELLED`，之后重新打开不补发 |

设置对象字段：`{reminderEnabled, todayReminderEnabled, dueSoonReminderEnabled, overdueReminderEnabled, defaultTaskView}`；`defaultTaskView` 取值 `LIST | BOARD`。

P2 五项均不可为 `null`，开关仅接收 JSON 布尔值；空对象返回当前设置。设置保存事务立即取消已关闭类型的 PENDING 提醒，总开关同时覆盖 CUSTOM；保留 SENT 和历史通知。重新开启仅更新设置，不恢复取消记录、不立即发送；之后任务保存仍遵守既有日期／去重规则及 DONE 回退决议。TASK_DONE 完成通知不受日期提醒开关影响。

## 12. 管理员（4）

批次 7：AD1～AD3 对应 P12 用户管理，AD4 对应独立 P13 平台统计。AD1 keyword 按字面子串匹配（转义 LIKE 通配符）；AD3 拒绝缺失、null、字符串、布尔、小数及额外字段，重复设置同状态幂等返回。

| 编号 | 方法 | 路径 | 权限 | 请求 | 返回 data | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| AD1 | GET | `/api/admin/users` | 管理员 | 分页 + `keyword? status?` | `PageResult<UserVO>` | 用户列表；`keyword` 匹配账号/昵称；`status` 取 0/1；按创建时间倒序、`id` 倒序；不返回密码 |
| AD2 | GET | `/api/admin/users/{id}` | 管理员 | 无 | `UserVO` | 用户详情 |
| AD3 | PATCH | `/api/admin/users/{id}/status` | 管理员 | `{status*}`（整数 `0` 或 `1`） | `UserVO` | 启用/禁用账号；禁止管理员禁用自己（返回 400）；禁用立即生效，被禁用用户已有 Token 在鉴权过滤器校验用户状态时被拒绝（返回 401，前端清 Token 回登录页）；允许禁用其他普通用户/管理员 |
| AD4 | GET | `/api/admin/statistics` | 管理员 | 无 | `{userTotal, userEnabledCount, userDisabledCount, taskTotalCount, reviewTotalCount}` | 平台基础统计；`userTotal` 为全部用户数，启用/禁用按 `status` 统计，任务与复盘为全平台记录总数 |

`UserVO`：`id, username, nickname, avatar, role, status, createTime`

## 13. 接口数量汇总

| 模块 | 数量 |
| --- | --- |
| 认证与个人资料 | 6 |
| 任务管理 | 11 |
| 任务分类 | 4 |
| 日程规划 | 4 |
| 通知中心 | 5 |
| 复盘管理 | 7 |
| 工作台 | 1 |
| 数据统计 | 4 |
| 个人中心设置 | 2 |
| 管理员 | 4 |
| 合计 | 48 |

## 14. 已确认的实现细节（原待确认项）

以下默认方案已于 2026-12-15 确认，与数据库设计 v0.4 第 7 节一致：

1. 定时提醒每日 08:00 扫描，并在任务创建/编辑/改期/改状态保存后即时触发满足条件的提醒：`TODAY`、`DUE_SOON`、`CUSTOM` 仅在 `remind_date = 今日` 时触发；`OVERDUE` 在 `remind_date <= 今日` 时触发一次（支持补发）。
2. 用户关闭提醒开关时，待触发记录置为 `CANCELLED`，重新打开不补发；`TASK_REMINDER`（自定义提醒日期）受提醒总开关控制，不设独立子开关；`TASK_DONE` 作为完成回执不受提醒开关影响。
3. 同一任务同一天命中多种提醒类型时，分别生成多条通知。
4. 新建或修改后的 `reminderDate` 早于今日返回 400（编辑未修改保留原值）；与 `deadline` 同时存在时必须满足 `reminderDate <= deadline`。
5. 分类 `sortOrder` 保留，C1 返回并按 `sortOrder`、`id` 升序，C2/C3 支持设置。
6. 任务创建 `priority` 默认 `MEDIUM`、`status` 固定 `TODO`（不接受 `status` 入参），状态通过 T7 切换。
7. A5/T5/C3/R4/P2 统一为 PATCH 局部更新语义：未传字段保持原值，显式 `null` 清空可空字段。
8. 工作台“即将到期”取未完成且 `deadline >= 今日` 的前 5 条；复盘统计日期分布为近 30 天每日复盘（`DAILY`）并补齐零值。
9. 任务描述、注意事项及复盘各多行文本字段统一上限 2000 字符。
10. `D1.todayReview` 与 `ReviewBriefVO` 增加 `summary` 摘要字段（最多 100 字符，按固定优先级截取）。
11. 保留 T6，并在任务列表（P2）与任务详情（P3）提供快捷修改优先级入口；看板视图忽略状态筛选。
12. 编辑资料昵称传入时必须为 1~50 字符（不可为空），支持静态预设头像路径选择且不提供上传接口；分类管理支持设置 `sortOrder`。
13. 被禁用账号携带已有 Token 请求返回 401，前端统一清 Token 回登录页；登录时账号被禁用仍返回 403。
14. 重复完成策略：当前状态已经是 `DONE` 时再次提交 `DONE` 不生成新的 `TASK_DONE`，不改写 `completeTime`；回退后再次进入 `DONE` 生成新的完成时间和完成通知。
15. DONE 回退后的逾期提醒：允许对因完成任务而取消、且 `remind_date <= 今日` 的 `OVERDUE` 记录恢复为 `PENDING` 并在状态接口事务提交后即时触发；已经 `SENT` 的记录不重发，过去日期的 `TODAY / DUE_SOON / CUSTOM` 不补发。
16. 禁用账号提醒扫描：定时扫描与保存后即时扫描均跳过 `status=0` 用户，不生成通知，也不修改 `PENDING`；重新启用后按当前日期规则恢复扫描。

