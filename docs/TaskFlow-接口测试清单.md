# TaskFlow 接口测试清单（Apifox 版）

> 适用版本：`backend/` 当前实现（Spring Boot 3.5.6）
> 接口总数：48 个业务接口 + 1 个健康检查接口
> 后端地址：`http://127.0.0.1:18080`，统一前缀 `/api`
> 演示账号：普通用户 `demo / demo123`，管理员 `admin / admin123`

这份清单按“建环境 → 登录拿 Token → 按模块逐个测”的顺序写，每个接口都标了**请求必填字段**、**具体测试用例**和**响应必含字段**，可以直接在 Apifox 里建目录和用例。

---

## 一、测试前准备

### 1. 启动后端

```bash
cd backend
mvn spring-boot:run
```

看到端口 `18080` 启动成功后，在 Apifox 里新建一个环境，变量如下：

| 变量名 | 初始值 | 说明 |
| --- | --- | --- |
| `baseUrl` | `http://127.0.0.1:18080` | 后端地址 |
| `userToken` | 空 | 普通用户 Token，登录后自动写入 |
| `user2Token` | 空 | 第二个普通用户 Token，用于测“访问别人数据返回 403” |
| `adminToken` | 空 | 管理员 Token，登录后自动写入 |
| `today` | 空 | 今天，`yyyy-MM-dd`，前置脚本自动写入 |
| `tomorrow` | 空 | 明天 |
| `yesterday` | 空 | 昨天 |
| `nextWeek` | 空 | 7 天后 |
| `year` | 空 | 当前年份 |
| `month` | 空 | 当前月份（1~12） |
| `taskId` | 空 | 测试任务 ID |
| `categoryId` | 空 | 测试分类 ID |
| `reviewId` | 空 | 测试复盘 ID |
| `notificationId` | 空 | 测试通知 ID |
| `dailyId` | 空 | 测试每日复盘 ID |
| `tempUserId` | 空 | 临时普通用户 ID（用于管理员禁用测试） |

### 2. 自动写入日期变量（Apifox 前置脚本）

在 Apifox 的“目录 → 前置操作 → 自定义脚本”里粘贴一次，所有接口都会自动带上：

```js
const pad = n => String(n).padStart(2, '0');
const fmt = d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const now = new Date();
const addDays = n => {
  const d = new Date(now);
  d.setDate(d.getDate() + n);
  return fmt(d);
};

pm.environment.set('today', fmt(now));
pm.environment.set('tomorrow', addDays(1));
pm.environment.set('yesterday', addDays(-1));
pm.environment.set('nextWeek', addDays(7));
pm.environment.set('year', String(now.getFullYear()));
pm.environment.set('month', String(now.getMonth() + 1));
```

> 后端按 `Asia/Shanghai` 时区取“今天”，建议在本地时区一致的电脑上测试，且不要在 23:59~00:01 之间测日期用例。

### 3. 登录后提取 Token（Apifox 后置脚本）

登录请求（A2）的后置脚本用这个，普通用户和管理员各建一个登录请求：

```js
const res = pm.response.json();

pm.test('登录成功', () => {
  pm.response.to.have.status(200);
  pm.expect(res.code).to.eql(200);
  pm.expect(res.data.token).to.be.a('string').and.not.empty;
});

// 普通用户登录请求写 userToken；管理员登录请求改成 adminToken
pm.environment.set('userToken', res.data.token);
```

普通用户请求统一加请求头：

```
Authorization: Bearer {{userToken}}
```

管理员请求统一加请求头：

```
Authorization: Bearer {{adminToken}}
```

有 JSON 请求体的请求加：

```
Content-Type: application/json
```

### 4. 公共断言脚本

**成功响应（HTTP 200）**：

```js
const res = pm.response.json();

pm.test('HTTP 200', () => pm.response.to.have.status(200));
pm.test('统一响应结构', () => {
  pm.expect(res).to.have.all.keys('code', 'message', 'data');
  pm.expect(res.code).to.eql(200);
  pm.expect(res.message).to.eql('success');
});
```

**错误响应**：

```js
const res = pm.response.json();

pm.test('错误响应结构正确', () => {
  pm.expect(res).to.have.all.keys('code', 'message', 'data');
  pm.expect(res.code).to.eql(pm.response.code);
  pm.expect(res.data).to.eql(null);
  pm.expect(res.message).to.be.a('string').and.not.empty;
});
```

> 所有错误响应的 HTTP 状态码和响应体里的 `code` 一致；`data` 字段始终存在，值为 `null`。

---

## 二、通用规则（先看一遍，少踩坑）

### 1. 统一响应格式

```json
{ "code": 200, "message": "success", "data": {} }
```

分页响应 `data` 的固定结构：

```json
{ "records": [], "total": 0, "page": 1, "pageSize": 10 }
```

### 2. HTTP 状态码约定

| HTTP / code | 什么时候出现 |
| --- | --- |
| 200 | 成功（查询、创建、更新、删除都返回 200） |
| 400 | 参数格式/范围不对、业务规则不满足、JSON 写错、请求体缺失、字段不支持 |
| 401 | 没带 Token、Token 过期/改过、账号被禁用后继续用旧 Token、登录账号密码错误 |
| 403 | 已登录但没权限：普通用户访问管理员接口、访问/修改别人的数据、登录已禁用账号 |
| 404 | 任务/分类/复盘/通知/用户不存在，或访问别人的不存在资源 |
| 405 | 请求方法不对（如用 GET 调登录接口） |
| 409 | 冲突：用户名重复、分类名重复、同一天重复写每日复盘 |
| 415 | `Content-Type` 不是 JSON |
| 500 | 服务器内部异常 |
| 503 | 健康检查发现数据库连不上 |

常用错误提示：

- 未登录：`请先登录`
- Token 失效：`登录状态已失效，请重新登录`
- 账号被禁用后使用旧 Token：`账号已被禁用，请重新登录`
- 无权限：`无权执行此操作`（部分接口有更具体提示）
- JSON 格式错误：`请求体缺失或 JSON 格式有误`
- 不支持的字段：`不支持的字段：xxx`

### 3. 字段规则

| 规则 | 说明 |
| --- | --- |
| 日期格式 | `yyyy-MM-dd`，年份 1000~9999；日期类字段在响应里也是这个格式 |
| 时间格式 | `yyyy-MM-dd HH:mm:ss` |
| 分页 | `page` 默认 1，最小 1；`pageSize` 默认 10，范围 1~50；超出范围或非整数返回 400 |
| PATCH 局部更新 | 没传的字段保持原值；显式传 `null` 清空可空字段（如 `description`、`deadline`、`categoryId`、`avatar`） |
| 多余字段 | 使用 JsonNode 校验的接口（任务、分类、复盘、设置、管理员改状态、任务哪些子接口）传未知字段会返回 400 `不支持的字段：xxx`；使用 DTO 的接口（注册、登录、个人资料、改密码）会忽略未知字段 |
| 任务排序 | 优先级 URGENT > HIGH > MEDIUM > LOW；同优先级截止日期早的在前（无截止日期排最后）；再按创建时间倒序、id 倒序 |
| 数据归属 | 普通用户只能看/改自己的数据；访问别人的数据返回 403，不存在返回 404 |
| 枚举 | 任务状态 `TODO / IN_PROGRESS / DONE`；优先级 `URGENT / HIGH / MEDIUM / LOW`；复盘类型 `DAILY / TASK`；默认视图 `LIST / BOARD` |
| 长度限制 | 用户名 4~20 位字母/数字/下划线；密码 6~20 位；昵称 1~50；任务标题 1~200；任务描述/注意事项 ≤2000；分类名 1~50；复盘标题 ≤200；复盘正文各 ≤2000；关键词 ≤200 |

### 4. 不建数据库也能造出的测试数据

以下操作会自动生成通知，测通知接口时直接用：

| 操作 | 生成的通知 |
| --- | --- |
| 创建未完成任务，且 `planDate = 今天` | `TODAY_TASK`，标题 `今日任务`，内容 `今日任务：<任务标题>` |
| 创建未完成任务，且 `deadline = 明天` | `DUE_SOON`，标题 `任务即将到期` |
| 创建未完成任务，且 `reminderDate = 今天` | `TASK_REMINDER`，标题 `任务提醒` |
| 调用 T7 把任务改成 `DONE` | `TASK_DONE`，标题 `任务已完成`，内容 `已完成任务：<任务标题>` |

> 提醒开关默认全开。如果先测了 P2 把 `reminderEnabled` 关掉，记得改回 `true`，否则造不出提醒通知。

### 5. 测试数据安全建议

- **不要改演示账号 demo/admin 的密码、昵称、状态**，也尽量不要用 demo 造大量数据。
- 推荐用 A1 注册 2 个临时账号（例如 `tf_a_1225`、`tf_b_1225`，用户名只能用字母/数字/下划线，4~20 位）来测普通用户流程：一个当 `userToken`，一个当 `user2Token` 测越权 403。
- 管理员接口的禁用测试，只禁用临时账号，测完再启用，**不要禁用 admin 自己**。
- 自己没有清理干净的数据，用对应删除接口删掉即可（任务 T9、分类 C4、复盘 R5）；注意系统没有删除用户接口，所以测试账号建议用临时用户名，不要拿真实账号乱测。
- 设置改过的开关（P2）测完恢复默认：提醒 4 个开关都 `true`，`defaultTaskView = "LIST"`。
- D1、ST1、ST3、ST4 的“空数据基线”需要账号还没有任务/复盘/通知；如果前面的用例已经在 `tf_a_1225` 上造了数据，可以再注册一个 `tf_c_1225` 专门用来测这些初始状态。

### 6. 推荐测试顺序

1. 公共冒烟：A2 登录 demo / admin → A4 查当前用户。
2. 准备临时账号：A1 注册 `tf_a_1225`、`tf_b_1225` → A2 分别登录，得到 `userToken`、`user2Token`。
3. 基础数据：P1 查设置、C1 查默认分类、T3 建任务。
4. 任务主流程：T1/T2/T4/T5/T6/T7/T8/T10/T11。
5. 日程、通知、复盘、工作台、统计：S1~S4、N1~N5、R1~R7、D1、ST1~ST4。
6. 管理员：AD1~AD4（用 `adminToken`，越权用例同时用 `userToken` 验证 403）。
7. 个人资料与设置收尾：A5、A6（用临时账号改密码，测完再改回或直接弃用）、P2 恢复默认。
8. 最后跑一次 A3 退出登录，以及 401/405/415 等通用异常用例。

---

## 三、接口速查表（必填字段一眼看）

| 编号 | 方法与路径 | 认证 | 必填请求字段/参数 |
| --- | --- | --- | --- |
| H | GET `/api/health` | 登录 | 无 |
| A1 | POST `/api/auth/register` | 公开 | 请求体：`username`、`password` |
| A2 | POST `/api/auth/login` | 公开 | 请求体：`username`、`password` |
| A3 | POST `/api/auth/logout` | 登录 | 无 |
| A4 | GET `/api/users/me` | 登录 | 无 |
| A5 | PATCH `/api/users/me` | 登录 | 无（按需传 `nickname`、`avatar`） |
| A6 | PUT `/api/users/me/password` | 登录 | 请求体：`oldPassword`、`newPassword` |
| P1 | GET `/api/settings` | 登录 | 无 |
| P2 | PATCH `/api/settings` | 登录 | 无（按需传 5 个设置字段） |
| C1 | GET `/api/categories` | 登录 | 无 |
| C2 | POST `/api/categories` | 登录 | 请求体：`name` |
| C3 | PATCH `/api/categories/{id}` | 登录 | 路径：`id` |
| C4 | DELETE `/api/categories/{id}` | 登录 | 路径：`id` |
| T1 | GET `/api/tasks` | 登录 | 无 |
| T2 | GET `/api/tasks/board` | 登录 | 无 |
| T3 | POST `/api/tasks` | 登录 | 请求体：`title` |
| T4 | GET `/api/tasks/{id}` | 登录 | 路径：`id` |
| T5 | PATCH `/api/tasks/{id}` | 登录 | 路径：`id` |
| T6 | PATCH `/api/tasks/{id}/priority` | 登录 | 路径：`id`；请求体：`priority` |
| T7 | PATCH `/api/tasks/{id}/status` | 登录 | 路径：`id`；请求体：`status` |
| T8 | PATCH `/api/tasks/{id}/plan-date` | 登录 | 路径：`id`；请求体：`planDate`（可为 null，但字段必须出现） |
| T9 | DELETE `/api/tasks/{id}` | 登录 | 路径：`id` |
| T10 | GET `/api/tasks/{id}/status-logs` | 登录 | 路径：`id` |
| T11 | GET `/api/tasks/{id}/reviews` | 登录 | 路径：`id` |
| S1 | GET `/api/schedule/month` | 登录 | Query：`year`、`month` |
| S2 | GET `/api/schedule/week` | 登录 | Query：`startDate` |
| S3 | GET `/api/schedule/day` | 登录 | Query：`date` |
| S4 | GET `/api/schedule/unscheduled` | 登录 | 无 |
| N1 | GET `/api/notifications` | 登录 | 无 |
| N2 | GET `/api/notifications/unread-count` | 登录 | 无 |
| N3 | GET `/api/notifications/{id}` | 登录 | 路径：`id` |
| N4 | PUT `/api/notifications/{id}/read` | 登录 | 路径：`id` |
| N5 | PUT `/api/notifications/read-all` | 登录 | 无 |
| R1 | GET `/api/reviews` | 登录 | 无 |
| R2 | POST `/api/reviews` | 登录 | 请求体：`reviewType`、`reviewDate`（TASK 另需 `title`） |
| R3 | GET `/api/reviews/{id}` | 登录 | 路径：`id` |
| R4 | PATCH `/api/reviews/{id}` | 登录 | 路径：`id` |
| R5 | DELETE `/api/reviews/{id}` | 登录 | 路径：`id` |
| R6 | GET `/api/reviews/daily` | 登录 | Query：`date` |
| R7 | GET `/api/reviews/daily/related-tasks` | 登录 | Query：`date` |
| D1 | GET `/api/dashboard/summary` | 登录 | 无 |
| ST1 | GET `/api/statistics/overview` | 登录 | 无 |
| ST2 | GET `/api/statistics/task-trend` | 登录 | 无（可选 `dimension`） |
| ST3 | GET `/api/statistics/priority-distribution` | 登录 | 无 |
| ST4 | GET `/api/statistics/reviews` | 登录 | 无 |
| AD1 | GET `/api/admin/users` | 管理员 | 无 |
| AD2 | GET `/api/admin/users/{id}` | 管理员 | 路径：`id` |
| AD3 | PATCH `/api/admin/users/{id}/status` | 管理员 | 路径：`id`；请求体：`status` |
| AD4 | GET `/api/admin/statistics` | 管理员 | 无 |

---

## 四、响应必含字段（公共对象）

Apifox 里可以给对应请求加“后置脚本”，检查这些字段都存在。注意：值为 `null` 时字段也必须出现在 JSON 里。

### 1. 登录/注册/用户

| 对象 | 必含字段 |
| --- | --- |
| `LoginVO` | `token`、`user{ id, username, nickname, avatar, role }` |
| `RegisterVO` | `id`、`username`、`nickname`、`role` |
| `UserVO` | `id`、`username`、`nickname`、`avatar`、`role`、`status`、`createTime` |
| `PageResult` | `records`、`total`、`page`、`pageSize` |

### 2. 任务/分类/日程

| 对象 | 必含字段 |
| --- | --- |
| `TaskVO` | `id`、`categoryId`、`categoryName`、`title`、`description`、`attentionNotes`、`priority`、`status`、`planDate`、`deadline`、`reminderDate`、`completeTime`、`createTime`、`updateTime` |
| `CategoryVO` | `id`、`name`、`color`、`sortOrder`、`taskCount` |
| `StatusLogVO` | `id`、`fromStatus`、`toStatus`、`createTime` |
| `ScheduleCountVO` | `date`、`total`、`completed` |
| `ScheduleDayVO` | `date`、`total`、`completed`、`tasks` |

`TaskVO` 的字段检查脚本示例：

```js
const task = pm.response.json().data;
const fields = ['id', 'categoryId', 'categoryName', 'title', 'description', 'attentionNotes',
  'priority', 'status', 'planDate', 'deadline', 'reminderDate', 'completeTime', 'createTime', 'updateTime'];

pm.test('TaskVO 字段齐全', () => {
  fields.forEach(key => pm.expect(task).to.have.property(key));
});
```

### 3. 通知/复盘

| 对象 | 必含字段 |
| --- | --- |
| `NotificationVO` | `id`、`taskId`、`type`、`title`、`content`、`isRead`、`readTime`、`createTime` |
| `ReviewBriefVO` | `id`、`reviewType`、`title`、`summary`、`reviewDate`、`taskId`、`taskTitle`、`createTime`、`updateTime` |
| `ReviewDetailVO` | 在 `ReviewBriefVO` 基础上再加 `achievements`、`actualResult`、`problems`、`lessons`、`improvementPlan`、`background`、`targetResult` |
| `ReviewTasksVO` | `planned`、`completed`、`unfinished`、`createdToday` |

### 4. 工作台/设置/统计/管理员

| 对象 | 必含字段 |
| --- | --- |
| 设置 `SettingVO` | `reminderEnabled`、`todayReminderEnabled`、`dueSoonReminderEnabled`、`overdueReminderEnabled`、`defaultTaskView` |
| 工作台 `Dashboard` | `todayTodoCount`、`todayDoneCount`、`overdueCount`、`todayCompletionRate`、`todayTasks`、`upcomingTasks`、`todayReview{ exists, reviewId, summary }`、`unreadNotificationCount`、`latestNotifications` |
| ST1 `overview` | `totalCount`、`doneCount`、`todoCount`、`inProgressCount`、`overdueCount`、`completionRate` |
| ST2 `task-trend` 每项 | `period`、`startDate`、`endDate`、`completedCount` |
| ST3 `priority-distribution` 每项 | `priority`、`count` |
| ST4 `reviews` | `totalCount`、`dailyCount`、`taskCount`、`recentReviews`、`dateDistribution`（每项 `date`、`count`） |
| AD4 `statistics` | `userTotal`、`userEnabledCount`、`userDisabledCount`、`taskTotalCount`、`reviewTotalCount` |

---

## 五、接口详细测试清单

> 每个接口的“必填字段”都指请求侧必须出现的字段或参数；响应字段按上面的公共对象检查即可。

### 0. 健康检查

#### H. GET `/api/health`

- **认证**：需要登录（没有 Token 也是 401，不是公开接口）
- **请求参数**：无
- **响应 `data`**：`{ "database": "UP" }`

| 用例 | 请求 | 预期结果 |
| --- | --- | --- |
| H-1 正常检查 | 带 `userToken` 请求 | HTTP 200，`code=200`，`data.database="UP"` |
| H-2 未登录 | 不带 Token | HTTP 401，`code=401`，`message="请先登录"` |
| H-3 数据库异常（可选） | 停掉 MySQL 后请求 | HTTP 503，`code=503`，`message="数据库暂不可用"`（测完恢复数据库） |

---

### A. 登录注册与个人中心

#### A1. POST `/api/auth/register`

- **认证**：公开（不要带 Token）
- **请求体必填字段**：`username`、`password`
- **可选字段**：`nickname`

| 字段 | 必填 | 类型/规则 | 说明 |
| --- | --- | --- | --- |
| `username` | 是 | 字符串，正则 `^[A-Za-z0-9_]{4,20}$` | 4~20 位字母、数字或下划线 |
| `password` | 是 | 字符串，6~20 位 | 密码 |
| `nickname` | 否 | 字符串，≤50 | 不传、空字符串或空白时默认用 `username` |

- **响应 `data`（RegisterVO）必含**：`id`、`username`、`nickname`、`role`
- 注册成功会自动创建默认设置（提醒全开、`defaultTaskView="LIST"`）和 3 个默认分类：`学习`、`工作`、`生活`。

| 用例 | 请求体/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| A1-1 正常注册 | `{"username":"tf_a_1225","password":"test123","nickname":"测试甲"}` | 200 | `data.role="USER"`，`data.nickname="测试甲"`，`data.id` 为正整数 |
| A1-2 不传昵称 | `{"username":"tf_b_1225","password":"test123"}` | 200 | `data.nickname="tf_b_1225"`；把 `data.id` 存到 `tempUserId`；该账号用于 `user2Token` |
| A1-3 昵称空白 | 同 A1-1，`"nickname":"   "` | 200 | `data.nickname` 等于 `username` |
| A1-4 用户名重复 | 再注册一次 `tf_a_1225` | 409 | `message="用户名已存在"` |
| A1-5 用户名格式错误 | `username` 分别为 `"abc"`、`"ab-cd"`、21 位字符串 | 400 | `message` 含 `用户名` 与 `4~20 位字母、数字或下划线` |
| A1-6 缺用户名/密码 | `{}` 或只传 `username` | 400 | 缺的字段提示 `不能为空` |
| A1-7 密码长度错误 | `password` 为 `"12345"`、21 位字符串 | 400 | `message` 含 `password` 与 `6~20 位` |
| A1-8 昵称超长 | `nickname` 为 51 个字符 | 400 | `message` 含 `nickname` 与 `50` |
| A1-9 JSON 格式错误 | 请求体写 `{bad` | 400 | `message="请求体缺失或 JSON 格式有误"` |
| A1-10 默认数据检查（联动） | 用新账号登录后调用 C1、P1 | 200 | 分类为 `学习/工作/生活`；设置的 4 个提醒开关为 `true`，`defaultTaskView="LIST"` |

---

#### A2. POST `/api/auth/login`

- **认证**：公开
- **请求体必填字段**：`username`、`password`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `username` | 是 | 用户名，非空 |
| `password` | 是 | 密码，非空 |

- **响应 `data`（LoginVO）必含**：`token`、`user{ id, username, nickname, avatar, role }`

| 用例 | 请求体/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| A2-1 普通用户登录 | `{"username":"tf_a_1225","password":"test123"}` | 200 | `data.token` 非空，`data.user.role="USER"`；后置脚本写入 `userToken` |
| A2-2 第二用户登录 | 用 `tf_b_1225` 登录 | 200 | 写入 `user2Token` |
| A2-3 demo 登录 | `demo / demo123` | 200 | `data.user.username="demo"`，`role="USER"` |
| A2-4 管理员登录 | `admin / admin123` | 200 | `data.user.role="ADMIN"`；后置脚本写入 `adminToken` |
| A2-5 密码错误 | 正确用户名 + 错误密码 | 401 | `message="用户名或密码错误"`，`data=null` |
| A2-6 用户名不存在 | 不存在的用户名 + 任意密码 | 401 | `message="用户名或密码错误"` |
| A2-7 缺字段 | `{"username":"demo"}` 或 `{}` | 400 | `message` 含缺少字段名和 `不能为空` |
| A2-8 已禁用账号登录（联动 AD3） | 管理员把 `tf_b_1225` 禁用后，用其账号登录 | 403 | `message="账号已被禁用，请联系管理员"` |

---

#### A3. POST `/api/auth/logout`

- **认证**：登录
- **请求参数/请求体**：无
- **响应 `data`**：`null`

> 后端是无状态 JWT，退出接口只返回成功，不会服务端吊销 Token；前端清掉本地 Token 即可。测试时不要断言“旧 Token 立即失效”。

| 用例 | 请求 | 预期结果 |
| --- | --- | --- |
| A3-1 正常退出 | 带 `userToken`，无请求体 | 200，`data=null` |
| A3-2 未登录退出 | 不带 Token | 401，`message="请先登录"` |

---

#### A4. GET `/api/users/me`

- **认证**：登录
- **请求参数**：无
- **响应 `data`（UserVO）必含**：`id`、`username`、`nickname`、`avatar`、`role`、`status`、`createTime`；不能出现 `password` 字段

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| A4-1 查当前用户 | 带 `userToken` | 200 | `data.username="tf_a_1225"`，`data.status=1`，没有 `password` 属性 |
| A4-2 管理员查自己 | 带 `adminToken` | 200 | `data.role="ADMIN"` |
| A4-3 不带 Token | 无 Authorization 头 | 401 | `message="请先登录"` |
| A4-4 假 Token | `Authorization: Bearer abc.def.ghi` | 401 | `message="登录状态已失效，请重新登录"` |
| A4-5 篡改 Token | 拿到有效 Token 后改掉最后 2 个字符 | 401 | 同上 |

---

#### A5. PATCH `/api/users/me`

- **认证**：登录
- **请求体**：可选 `nickname`、`avatar`；局部更新语义
- **必填字段**：无；但传了 `nickname` 就必须是 1~50 个非空白字符，传了 `avatar` 就必须是合法路径或 `null`
- **测试账号**：建议用 `tf_b_1225`（`user2Token`）来改，避免改坏 demo

| 字段 | 必填 | 类型/规则 | 说明 |
| --- | --- | --- | --- |
| `nickname` | 否 | 字符串，1~50，不能全为空格 | 不传保持原值；传 `null` 或空串返回 400 |
| `avatar` | 否 | 字符串或 `null`，≤255 | 可以是 `/static/avatars/default.png` 这类静态图片路径（支持 `png/jpg/jpeg/gif/webp/svg`）；传 `null` 清空头像 |

- **响应 `data`**：`UserVO`（字段同 A4）
- 说明：此接口使用 DTO 接收，多余字段会被忽略，不会报 `不支持的字段`。

| 用例 | 请求体 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| A5-1 改昵称 | `{"nickname":"小乙"}` | 200 | `data.nickname="小乙"`，其他字段不变 |
| A5-2 改头像 | `{"avatar":"/static/avatars/default.png"}` | 200 | `data.avatar="/static/avatars/default.png"` |
| A5-3 清空头像 | `{"avatar":null}` | 200 | `data.avatar=null` |
| A5-4 空对象 | `{}` | 200 | 返回当前用户信息，字段不变 |
| A5-5 昵称非法 | `{"nickname":""}`、`{"nickname":"   "}`、`{"nickname":null}`、51 字昵称 | 400 | `message="昵称不能为空且长度需为 1~50 个字符"` |
| A5-6 头像非法 | `{"avatar":"http://x/a.png"}`、`{"avatar":"/etc/passwd"}`、`{"avatar":"/static/a.txt"}`、超过 255 字符 | 400 | `message="头像仅支持不超过 255 个字符的静态预设头像路径"` |
| A5-7 未登录 | 不带 Token 改昵称 | 401 | `message="请先登录"` |

---

#### A6. PUT `/api/users/me/password`

- **认证**：登录
- **请求体必填字段**：`oldPassword`、`newPassword`（都必须 6~20 位）
- **响应 `data`**：`null`
- **测试账号**：只在 `tf_b_1225` 上测，测完可改回 `test123`

| 字段 | 必填 | 类型/规则 |
| --- | --- | --- |
| `oldPassword` | 是 | 6~20 位，当前密码 |
| `newPassword` | 是 | 6~20 位，新密码，且不能与旧密码相同 |

| 用例 | 请求体 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| A6-1 旧密码错误 | `{"oldPassword":"wrong1","newPassword":"newpass123"}` | 400 | `message="旧密码错误"` |
| A6-2 新旧密码相同 | `{"oldPassword":"test123","newPassword":"test123"}` | 400 | `message="新密码不能与旧密码相同"` |
| A6-3 新密码太短/太长 | 5 位、21 位，或字段缺失 | 400 | `message` 含对应字段和 `6~20 位` / `不能为空` |
| A6-4 修改成功 | `{"oldPassword":"test123","newPassword":"test456"}` | 200 | `data=null` |
| A6-5 验证旧密码失效 | 立即用 `test123` 登录 | 401 | `message="用户名或密码错误"` |
| A6-6 验证新密码生效 | 用 `test456` 登录 | 200 | 拿到新 Token；测完可再改回 `test123` |
| A6-7 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

### P. 个人设置

#### P1. GET `/api/settings`

- **认证**：登录
- **请求参数**：无
- **响应 `data` 必含**：`reminderEnabled`、`todayReminderEnabled`、`dueSoonReminderEnabled`、`overdueReminderEnabled`、`defaultTaskView`（前 4 个是布尔值，最后一个是 `LIST` 或 `BOARD`）

| 用例 | 请求 | 预期结果 |
| --- | --- | --- |
| P1-1 默认设置 | 用新注册的 `tf_a_1225` 请求 | 200，4 个开关都是 `true`，`defaultTaskView="LIST"` |
| P1-2 未登录 | 不带 Token | 401，`message="请先登录"` |

---

#### P2. PATCH `/api/settings`

- **认证**：登录
- **请求体**：只能出现以下 5 个字段，全部可选；出现其他字段返回 400 `不支持的字段：xxx`
- **必填字段**：无；空对象 `{}` 返回当前设置

| 字段 | 必填 | 类型/规则 |
| --- | --- | --- |
| `reminderEnabled` | 否 | JSON 布尔值 |
| `todayReminderEnabled` | 否 | JSON 布尔值 |
| `dueSoonReminderEnabled` | 否 | JSON 布尔值 |
| `overdueReminderEnabled` | 否 | JSON 布尔值 |
| `defaultTaskView` | 否 | 字符串，`LIST` 或 `BOARD` |

- **响应 `data`**：最新的完整设置（5 个字段）
- 行为说明：把总开关或某个子开关关掉时，会把对应 `PENDING` 的提醒记录置为取消；再打开不会恢复已取消的提醒，需要任务重新触发（T5 改任务或 T8 改计划日期）。

| 用例 | 请求体 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| P2-1 只改视图 | `{"defaultTaskView":"BOARD"}` | 200 | `data.defaultTaskView="BOARD"`，其他设置保持原值 |
| P2-2 关闭某子开关 | `{"todayReminderEnabled":false}` | 200 | `data.todayReminderEnabled=false`，`data.reminderEnabled` 不变 |
| P2-3 空对象 | `{}` | 200 | 返回当前设置，无变化 |
| P2-4 字符串当布尔值 | `{"reminderEnabled":"true"}` | 400 | `message="reminderEnabled 必须为布尔值"` |
| P2-5 数字当布尔值 | `{"reminderEnabled":1}` | 400 | 同上 |
| P2-6 null 布尔值 | `{"reminderEnabled":null}` | 400 | 同上 |
| P2-7 非法视图 | `{"defaultTaskView":"GRID"}` | 400 | `message` 含 `defaultTaskView 枚举值无效` |
| P2-8 多余字段 | `{"theme":"dark"}` | 400 | `message="不支持的字段：theme"` |
| P2-9 关总开关后不产生提醒（联动） | 先 `{"reminderEnabled":false}`，再 T3 创建 `planDate=今天` 的任务 | 任务创建成功，但通知未读数不增加 | 把 `reminderEnabled` 改回 `true` 后再建一个今日任务，未读数应 +1 |
| P2-10 恢复默认（收尾） | `{"reminderEnabled":true,"todayReminderEnabled":true,"dueSoonReminderEnabled":true,"overdueReminderEnabled":true,"defaultTaskView":"LIST"}` | 200 | 5 个字段都恢复默认 |

---

### C. 分类管理

#### C1. GET `/api/categories`

- **认证**：登录
- **请求参数**：无
- **响应 `data`**：`CategoryVO[]`，每个元素必含 `id`、`name`、`color`、`sortOrder`、`taskCount`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| C1-1 默认分类 | 用 `userToken` 请求 | 200 | 包含 `学习`、`工作`、`生活` 3 个；按 `sortOrder` 升序、`id` 升序；`taskCount=0` |
| C1-2 只返回自己的分类 | 用 `user2Token` 请求 | 200 | 看不到 `userToken` 用户新建的分类 |
| C1-3 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### C2. POST `/api/categories`

- **认证**：登录
- **请求体必填字段**：`name`
- **请求体可选字段**：`color`、`sortOrder`
- **响应 `data`（CategoryVO）必含**：`id`、`name`、`color`、`sortOrder`、`taskCount`

| 字段 | 必填 | 类型/规则 | 说明 |
| --- | --- | --- | --- |
| `name` | 是 | 字符串，1~50，不能空白 | 同一用户下不能重名（重复返回 409） |
| `color` | 否 | 字符串或 `null`，≤20 | 例如 `#4F7CFF` |
| `sortOrder` | 否 | JSON 整数，默认 `0` | 排序值，越小越靠前 |

| 用例 | 请求体 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| C2-1 正常创建 | `{"name":"测试分类","color":"#123456","sortOrder":5}` | 200 | 把返回的 `id` 存到 `categoryId`；`taskCount=0`，字段与请求一致 |
| C2-2 只传名称 | `{"name":"临时分类"}` | 200 | `color=null`，`sortOrder=0` |
| C2-3 重名 | 再创建 `{"name":"测试分类"}`，或创建已存在的 `{"name":"学习"}` | 409 | `message="数据已存在"` |
| C2-4 名称为空/超长 | `{}`、`{"name":""}`、`{"name":"   "}`、51 个字符 | 400 | 缺失或非法名称返回 400，`message` 含 `分类名称` 或 `name` |
| C2-5 颜色超长 | `color` 为 21 个字符 | 400 | `message` 含 `color` |
| C2-6 排序值非整数 | `{"name":"x","sortOrder":"5"}` 或 `1.5` | 400 | `message="sortOrder 必须为整数"` |
| C2-7 多余字段 | `{"name":"x","icon":"star"}` | 400 | `message="不支持的字段：icon"` |
| C2-8 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### C3. PATCH `/api/categories/{id}`

- **认证**：登录
- **路径参数**：`id`（分类 ID）
- **请求体**：可选 `name`、`color`、`sortOrder`；不传保持原值；`color` 传 `null` 清空
- **响应 `data`**：`CategoryVO`
- 约束：`name` 不能传 `null` 或空白；`color` 可以传 `null`；重名（改和其他分类同名）返回 409

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| C3-1 改名 | 用 `userToken`：`PATCH /api/categories/{{categoryId}}`，`{"name":"改名分类"}` | 200 | `data.name="改名分类"`，`color`、`sortOrder` 保持原值 |
| C3-2 清空颜色 | `{"color":null}` | 200 | `data.color=null` |
| C3-3 改排序 | `{"sortOrder":9}` | 200 | `data.sortOrder=9` |
| C3-4 改成自己的原名 | `{"name":"改名分类"}`（与当前相同） | 200 | 允许保存，不报冲突 |
| C3-5 改成别人的名字 | `{"name":"学习"}`（自己已有同名分类） | 409 | `message="数据已存在"` |
| C3-6 名称非法 | `{"name":null}`、`{"name":""}`、`{"name":"   "}` | 400 | `message` 含 `name` |
| C3-7 多余字段 | `{"icon":"star"}` | 400 | `message="不支持的字段：icon"` |
| C3-8 越权 | 用 `user2Token` 改 `userToken` 的 `categoryId` | 403 | `message="无权操作此分类"` |
| C3-9 不存在 | 用 `userToken` 改 `999999999` | 404 | `message="分类不存在"` |

---

#### C4. DELETE `/api/categories/{id}`

- **认证**：登录
- **路径参数**：`id`
- **响应 `data`**：`null`
- 说明：删除分类后，原来属于该分类的任务不会删除，任务的 `categoryId`、`categoryName` 变为 `null`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| C4-1 正常删除（联动） | 先用 T3 在 `categoryId` 下建一个任务，再 `DELETE /api/categories/{{categoryId}}` | 200，`data=null` | C1 不再出现该分类；T4 查任务仍为 200，且 `categoryId=null`、`categoryName=null` |
| C4-2 重复删除 | 再删同一个分类 | 404 | `message="分类不存在"` |
| C4-3 越权 | 用 `user2Token` 删 `userToken` 的分类 | 403 | `message="无权操作此分类"` |
| C4-4 不存在 | 删除 `999999999` | 404 | `message="分类不存在"` |
| C4-5 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

### T. 任务管理

#### T1. GET `/api/tasks`

- **认证**：登录
- **Query 参数**：全部可选

| 参数 | 类型/规则 | 说明 |
| --- | --- | --- |
| `page` | 整数，≥1，默认 1 | 页码 |
| `pageSize` | 整数，1~50，默认 10 | 每页条数 |
| `status` | `TODO` / `IN_PROGRESS` / `DONE` | 状态筛选，非法值 400 |
| `priority` | `URGENT` / `HIGH` / `MEDIUM` / `LOW` | 优先级筛选 |
| `categoryId` | 正整数 | 分类筛选 |
| `keyword` | 字符串，≤200 | 匹配标题或描述，支持 `%`、`_` 作为普通字符（已转义） |
| `dateField` | `plan` / `deadline` / `reminder` | 日期筛选字段；传了 `startDate` 或 `endDate` 时必须传它 |
| `startDate` | `yyyy-MM-dd` | 起始日期（含当天） |
| `endDate` | `yyyy-MM-dd` | 结束日期（含当天），不能早于 `startDate` |

- **响应 `data`**：分页 `PageResult<TaskVO>`
- 排序固定：优先级从高到低 → 截止日期早的在前（无截止日期最后）→ `createTime` 倒序 → `id` 倒序

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T1-1 默认分页 | `GET /api/tasks` | 200 | `page=1`，`pageSize=10`，`records` 为数组，`total` 是当前用户任务总数 |
| T1-2 指定分页 | `?page=1&pageSize=2` | 200 | `records.length <= 2`，`pageSize=2` |
| T1-3 筛选组合 | `?priority=HIGH&status=TODO&categoryId={{categoryId}}&keyword=测试` | 200 | 结果里的任务都满足这些条件 |
| T1-4 只按状态 | `?status=IN_PROGRESS` | 200 | 所有 `records[].status="IN_PROGRESS"` |
| T1-5 日期范围 | `?dateField=plan&startDate={{today}}&endDate={{nextWeek}}` | 200 | 所有 `planDate` 在当前范围内 |
| T1-6 关键词通配符 | 建标题含 `%` 的任务，再用 `keyword=%` 查 | 200 | 只匹配真正包含 `%` 的任务，不匹配所有任务 |
| T1-7 非法分页 | `?page=0`、`?pageSize=51`、`?page=abc` | 400 | `message` 含范围或“必须为整数” |
| T1-8 非法枚举 | `?status=BAD`、`?priority=BAD` | 400 | `message` 含对应字段和“枚举值无效” |
| T1-9 非法分类 ID | `?categoryId=0`、`?categoryId=abc` | 400 | `message="分类 ID 无效"` |
| T1-10 日期参数不完整 | `?startDate={{today}}`（不带 `dateField`） | 400 | `message="日期筛选需要 dateField"` |
| T1-11 日期格式/顺序错误 | `?dateField=plan&startDate=2026-2-1`；`startDate={{nextWeek}}&endDate={{today}}` | 400 | 分别提示格式错误、`开始日期不能晚于结束日期` |
| T1-12 关键词过长 | `keyword` 为 201 个字符 | 400 | `message="关键词过长"` |
| T1-13 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### T2. GET `/api/tasks/board`

- **认证**：登录
- **Query 参数**：`limit`（1~200，默认 100）、以及 T1 的筛选参数（`page`、`pageSize` 无效；`status` 会被忽略）

| 参数 | 说明 |
| --- | --- |
| `limit` | 每个状态列最多返回多少条，默认 100；`counts` 不受 limit 影响 |
| `priority` / `categoryId` / `keyword` / `dateField` / `startDate` / `endDate` | 与 T1 相同 |

- **响应 `data` 必含**：`TODO`（数组）、`IN_PROGRESS`（数组）、`DONE`（数组）、`counts{ TODO, IN_PROGRESS, DONE }`（数字）

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T2-1 默认看板 | `GET /api/tasks/board` | 200 | 3 个状态数组都存在，`counts` 有 3 个数字键；每列长度 ≤ 100 |
| T2-2 限制条数 | `?limit=1` | 200 | 每个数组长度 ≤1；`counts` 仍是各状态总数量（可以大于 1） |
| T2-3 传 status 被忽略 | `?status=BAD` 或 `?status=DONE` | 200 | 不报错，仍返回三个状态列，内容与不传 `status` 一致 |
| T2-4 带筛选 | `?priority=HIGH&keyword=测试` | 200 | 每一列里的任务都满足筛选条件 |
| T2-5 非法 limit | `?limit=0`、`?limit=201`、`?limit=abc` | 400 | `message` 含 `limit` |
| T2-6 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### T3. POST `/api/tasks`

- **认证**：登录
- **请求体必填字段**：`title`
- **可选字段**：`description`、`attentionNotes`、`categoryId`、`priority`、`planDate`、`deadline`、`reminderDate`
- **不支持字段**：`status` 等任何不在列表里的字段都会返回 400 `不支持的字段：xxx`

| 字段 | 必填 | 类型/规则 | 说明 |
| --- | --- | --- | --- |
| `title` | 是 | 字符串，1~200，不能空白 | 任务名称 |
| `description` | 否 | 字符串或 `null`，≤2000 | 描述 |
| `attentionNotes` | 否 | 字符串或 `null`，≤2000 | 注意事项 |
| `categoryId` | 否 | 正整数或 `null` | 必须是当前用户的分类 |
| `priority` | 否 | `URGENT/HIGH/MEDIUM/LOW`，默认 `MEDIUM` | 传 `null` 会被判非法 |
| `planDate` | 否 | `yyyy-MM-dd` 或 `null` | 计划日期，不能晚于截止日期 |
| `deadline` | 否 | `yyyy-MM-dd` 或 `null` | 截止日期，不能早于计划日期；不能是 `9999-12-31` |
| `reminderDate` | 否 | `yyyy-MM-dd` 或 `null` | 不能晚于截止日期；新建时不能早于今天 |

- **响应 `data`（TaskVO）必含**：全部 14 个字段（见第四节）；创建后 `status="TODO"`，`completeTime=null`

| 用例 | 请求体 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T3-1 最小创建 | `{"title":"测试任务A"}` | 200 | 把 `id` 存到 `taskId`；`priority="MEDIUM"`，`status="TODO"`，`completeTime=null`，`createTime/updateTime` 非空 |
| T3-2 完整字段创建 | `{"title":"完整任务","description":"描述","attentionNotes":"注意","categoryId":{{categoryId}},"priority":"HIGH","planDate":"{{today}}","deadline":"{{nextWeek}}","reminderDate":"{{today}}"}` | 200 | `categoryName` 等于分类名；日期与传入一致；因为 `planDate=今天`，会产生一条 `TODAY_TASK` 通知 |
| T3-3 只填标题为空白/缺失 | `{}`、`{"title":""}`、`{"title":"   "}`、`{"title":null}` | 400 | `message` 含 `任务名称不能为空` 或 `title` |
| T3-4 标题超长 | `title` 201 个字符 | 400 | `message` 含 `title` |
| T3-5 描述/注意事项超长 | `description` 或 `attentionNotes` 2001 个字符 | 400 | `message` 含对应字段名 |
| T3-6 传 status | `{"title":"x","status":"DONE"}` | 400 | `message="不支持的字段：status"` |
| T3-7 非法优先级 | `{"title":"x","priority":"BAD"}`、`{"title":"x","priority":null}` | 400 | `message` 含 `priority` |
| T3-8 非法分类 | `categoryId` 为不存在 ID、别人的分类 ID、0、字符串 | 400 | 不存在/不属于当前用户时 `message="分类不存在或不属于当前用户"` |
| T3-9 日期关系错误 | `planDate={{nextWeek}}, deadline={{today}}` | 400 | `message="截止日期不能早于计划日期"` |
| T3-10 提醒晚于截止 | `{"title":"x","deadline":"{{today}}","reminderDate":"{{nextWeek}}"}` | 400 | `message="提醒日期不能晚于截止日期"` |
| T3-11 提醒早于今天 | `{"title":"x","reminderDate":"{{yesterday}}"}` | 400 | `message="提醒日期不能早于今日"` |
| T3-12 截止日期上限 | `{"title":"x","deadline":"9999-12-31"}` | 400 | `message="截止日期超出提醒支持范围"` |
| T3-13 日期格式错误 | `planDate: "2026-2-1"`、`planDate: "2026-13-40"` | 400 | 分别提示格式应为 `yyyy-MM-dd`、日期无效 |
| T3-14 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### T4. GET `/api/tasks/{id}`

- **认证**：登录
- **路径参数**：`id`（任务 ID）
- **响应 `data`**：`TaskVO`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T4-1 查自己的任务 | 带 `userToken`：`GET /api/tasks/{{taskId}}` | 200 | 返回的 `id` 与 `taskId` 一致，14 个字段都有 |
| T4-2 查别人任务 | 带 `user2Token`：`GET /api/tasks/{{taskId}}` | 403 | `message="无权访问此任务"` |
| T4-3 任务不存在 | `GET /api/tasks/999999999` | 404 | `message="任务不存在或已删除"` |
| T4-4 非数字 ID | `GET /api/tasks/abc` | 400 | `message` 非空（参数类型错误） |
| T4-5 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### T5. PATCH `/api/tasks/{id}`

- **认证**：登录
- **路径参数**：`id`
- **请求体**：可选，字段与 T3 相同（`title`、`description`、`attentionNotes`、`categoryId`、`priority`、`planDate`、`deadline`、`reminderDate`），不能传 `status`
- **局部更新规则**：没传的字段保持原值；`description`、`attentionNotes`、`categoryId`、`planDate`、`deadline`、`reminderDate` 传 `null` 可以清空；`title`、`priority` 不能清空
- **响应 `data`**：`TaskVO`

| 用例 | 请求体 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T5-1 只改标题 | `{"title":"新标题"}` | 200 | `title` 变了，其他字段保持原值 |
| T5-2 清空可空字段 | `{"description":null,"deadline":null,"reminderDate":null,"categoryId":null}` | 200 | 这些字段都变成 `null`；`categoryName` 也变 `null` |
| T5-3 空对象 | `{}` | 200 | 返回当前任务，无变化 |
| T5-4 传 status | `{"status":"DONE"}` | 400 | `message="不支持的字段：status"` |
| T5-5 标题非法 | `{"title":null}`、`{"title":""}`、`{"title":"   "}`、201 字 | 400 | `message` 含 `title` 或 `任务名称不能为空` |
| T5-6 优先级非法 | `{"priority":null}`、`{"priority":"BAD"}` | 400 | `message` 含 `priority` |
| T5-7 日期关系错误 | 在已有 `deadline={{today}}` 的任务上 `{"planDate":"{{nextWeek}}"}` | 400 | `message="计划日期不能晚于截止日期"` |
| T5-8 提醒改成过去 | `{"reminderDate":"{{yesterday}}"}` | 400 | `message="提醒日期不能早于今日"` |
| T5-9 越权 | 用 `user2Token` 调 `PATCH /api/tasks/{{taskId}}` | 403 | `message="无权访问此任务"` |
| T5-10 不存在 | 改 `999999999` | 404 | `message="任务不存在或已删除"` |

> 关于旧提醒日期：代码只拦截“新建时或修改后早于今天”的提醒日期；如果任务的旧 `reminderDate` 已经是过去日期，更新其他字段且不改 `reminderDate` 时不会报错。这个场景需要跨天构造，平时可跳过。

---

#### T6. PATCH `/api/tasks/{id}/priority`

- **认证**：登录
- **路径参数**：`id`
- **请求体必填字段**：`priority`
- **响应 `data`**：`TaskVO`

| 字段 | 必填 | 类型/规则 |
| --- | --- | --- |
| `priority` | 是 | `URGENT` / `HIGH` / `MEDIUM` / `LOW` |

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T6-1 改优先级 | `PATCH /api/tasks/{{taskId}}/priority`，`{"priority":"URGENT"}` | 200 | `data.priority="URGENT"` |
| T6-2 缺字段 | `{}` | 400 | `message="priority 枚举值无效"` |
| T6-3 值非法 | `{"priority":"BAD"}`、`{"priority":null}` | 400 | `message="priority 枚举值无效"` |
| T6-4 多余字段 | `{"priority":"HIGH","status":"DONE"}` | 400 | `message="不支持的字段：status"` |
| T6-5 越权 | 用 `user2Token` 调 | 403 | `message="无权访问此任务"` |
| T6-6 不存在 | `999999999` | 404 | `message="任务不存在或已删除"` |

---

#### T7. PATCH `/api/tasks/{id}/status`

- **认证**：登录
- **路径参数**：`id`
- **请求体必填字段**：`status`
- **响应 `data`**：`TaskVO`

| 字段 | 必填 | 类型/规则 |
| --- | --- | --- |
| `status` | 是 | `TODO` / `IN_PROGRESS` / `DONE` |

行为要点：

- 改成 `DONE` 会写入 `completeTime`，同时插入一条 `TASK_DONE` 通知（标题 `任务已完成`，内容 `已完成任务：<标题>`）。
- 从 `DONE` 改回其他状态会清空 `completeTime`。
- 改成和当前相同的状态：直接返回当前任务，不新增状态日志、不新增通知、`completeTime` 不变（幂等）。
- 每次真正发生状态变化，都会在 T10 里多一条日志。

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T7-1 TODO → IN_PROGRESS | 用一个 `TODO` 任务，`{"status":"IN_PROGRESS"}` | 200 | `status="IN_PROGRESS"`，`completeTime=null`；T10 多一条 `TODO→IN_PROGRESS` 日志 |
| T7-2 IN_PROGRESS → DONE | `{"status":"DONE"}` | 200 | `status="DONE"`，`completeTime` 非空；未读通知数 +1，最新一条 `type="TASK_DONE"`、`taskId={{taskId}}`、`title="任务已完成"`；T10 多一条 `IN_PROGRESS→DONE` 日志 |
| T7-3 重复完成（幂等） | 再传一次 `{"status":"DONE"}` | 200 | `completeTime` 和上一次完全相同；状态日志数量不变；通知数量不增加 |
| T7-4 DONE → TODO | `{"status":"TODO"}` | 200 | `status="TODO"`，`completeTime=null`；状态日志多一条 `DONE→TODO` |
| T7-5 再次完成 | `{"status":"DONE"}` | 200 | `completeTime` 重新写入非空；再产生一条 `TASK_DONE` 通知 |
| T7-6 非法值/缺字段 | `{}`、`{"status":"BAD"}`、`{"status":null}` | 400 | `message="status 枚举值无效"` |
| T7-7 多余字段 | `{"status":"DONE","priority":"HIGH"}` | 400 | `message="不支持的字段：priority"` |
| T7-8 越权 | 用 `user2Token` 调 | 403 | `message="无权访问此任务"` |
| T7-9 不存在 | `999999999` | 404 | `message="任务不存在或已删除"` |

---

#### T8. PATCH `/api/tasks/{id}/plan-date`

- **认证**：登录
- **路径参数**：`id`
- **请求体必填字段**：`planDate`（**字段必须出现**，值可以是 `null` 或 `yyyy-MM-dd`）
- **响应 `data`**：`TaskVO`

| 字段 | 必填 | 类型/规则 |
| --- | --- | --- |
| `planDate` | 是 | `yyyy-MM-dd` 或 `null` |

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T8-1 安排到今日 | `{"planDate":"{{today}}"}` | 200 | `data.planDate={{today}}`；日程 S1/S3 能查到；未完成任务会产生今日任务通知 |
| T8-2 清空计划日期 | `{"planDate":null}` | 200 | `data.planDate=null`；任务出现在 S4 未安排列表 |
| T8-3 缺字段 | `{}` | 400 | `message="planDate 字段必须出现"` |
| T8-4 格式非法 | `{"planDate":"2026-2-1"}`、`{"planDate":"abc"}` | 400 | `message` 含 `planDate` |
| T8-5 晚于截止日期 | 先保证任务 `deadline={{today}}`，再传 `{"planDate":"{{nextWeek}}"}` | 400 | `message="计划日期不能晚于截止日期"` |
| T8-6 多余字段 | `{"planDate":"{{today}}","status":"DONE"}` | 400 | `message="不支持的字段：status"` |
| T8-7 越权 | 用 `user2Token` 调 | 403 | `message="无权访问此任务"` |

---

#### T9. DELETE `/api/tasks/{id}`

- **认证**：登录
- **路径参数**：`id`
- **响应 `data`**：`null`
- 说明：删除任务会级联删除它的状态日志和提醒记录；关联的通知、事项复盘的 `taskId` 会被置为 `null`（通知和复盘本身保留）

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T9-1 删除自己的任务 | 建议新建一个临时任务 `tempTaskId`：含状态日志、且已产生通知和关联事项复盘，再 `DELETE /api/tasks/{{tempTaskId}}` | 200，`data=null` | `GET /api/tasks/{{tempTaskId}}` 返回 404；T1/T2 不再出现该任务；T10 也返回 404 |
| T9-2 关联数据保留 | 查删除前通知/事项复盘 | 200 | 通知仍可 N3 查到，但 `taskId=null`；复盘仍可 R3 查到，但 `taskId=null`、`taskTitle=null` |
| T9-3 重复删除 | 再删同 ID | 404 | `message="任务不存在或已删除"` |
| T9-4 越权 | 用 `user2Token` 删 `userToken` 的任务 | 403 | `message="无权访问此任务"` |
| T9-5 不存在 | 删除 `999999999` | 404 | `message="任务不存在或已删除"` |
| T9-6 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### T10. GET `/api/tasks/{id}/status-logs`

- **认证**：登录
- **路径参数**：`id`
- **响应 `data`**：`StatusLogVO[]`，每个元素必含 `id`、`fromStatus`、`toStatus`、`createTime`；按 `createTime` 倒序、`id` 倒序

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T10-1 新建任务有初始日志 | 查一个刚创建的任务 | 200 | 至少 1 条日志，最后一条（数组末尾）是 `fromStatus=null`、`toStatus="TODO"` |
| T10-2 状态流转后日志增加 | 对任务依次做 T7 的 `TODO→IN_PROGRESS→DONE` 后查看 | 200 | 日志数量比之前多 2 条；最新一条是 `IN_PROGRESS→DONE`，排序为倒序 |
| T10-3 幂等状态不写日志 | 再传一次 `DONE` 后查看 | 200 | 日志数量不变 |
| T10-4 越权 | 用 `user2Token` 查 | 403 | `message="无权访问此任务"` |
| T10-5 不存在 | 查 `999999999` | 404 | `message="任务不存在或已删除"` |

---

#### T11. GET `/api/tasks/{id}/reviews`

- **认证**：登录
- **路径参数**：`id`
- **响应 `data`**：`ReviewBriefVO[]`（只包含绑定到该任务的 `TASK` 类型复盘），按 `createTime` 倒序、`id` 倒序

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| T11-1 无关联复盘 | 查一个没写过事项复盘的任务 | 200 | `data=[]` |
| T11-2 有事项复盘 | 先通过 R2 创建一条 `reviewType="TASK"`、`taskId={{taskId}}` 的复盘，再查 | 200 | 数组包含该复盘；每项都有 `id`、`reviewType`、`title`、`summary`、`reviewDate`、`taskId`、`taskTitle`、`createTime`、`updateTime` |
| T11-3 每日复盘不出现 | 只写 `DAILY` 复盘后再查任意任务 | 200 | 不包含 `DAILY` 复盘 |
| T11-4 越权 | 用 `user2Token` 查 | 403 | `message="无权访问此任务"` |
| T11-5 不存在 | 查 `999999999` | 404 | `message="任务不存在或已删除"` |

---

### S. 日程规划

#### S1. GET `/api/schedule/month`

- **认证**：登录
- **Query 必填**：`year`（1000~9999）、`month`（1~12）
- **响应 `data`**：`ScheduleCountVO[]`，每项必含 `date`、`total`、`completed`；**只返回有任务的日期**，按日期升序

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| S1-1 查当前月 | `?year={{year}}&month={{month}}` | 200 | 数组按 `date` 升序；每项 `total >= completed >= 0`；所有 `date` 都在该月内 |
| S1-2 某天有任务 | 先建 2 个 `planDate={{today}}` 的任务并完成其中 1 个，再查当月 | 200 | `today` 对应项 `total=2`、`completed=1` |
| S1-3 缺参数 | 只传 `year`、只传 `month`、都不传 | 400 | `message="year 和 month 必填"` |
| S1-4 参数越界/非整数 | `month=0`、`month=13`、`year=999`、`year=abc` | 400 | `message` 含范围或“必须为整数” |
| S1-5 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### S2. GET `/api/schedule/week`

- **认证**：登录
- **Query 必填**：`startDate`（`yyyy-MM-dd`，年份 1000~9999）
- **响应 `data`**：`ScheduleCountVO[]`，范围为 `startDate` 起 7 天，只返回有任务的日期，升序

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| S2-1 正常查询 | `?startDate={{today}}` | 200 | 所有 `date` 都在 `[today, today+6天]` 内，升序 |
| S2-2 边界日期 | `?startDate=9999-12-28` | 400 | `message="日期超出范围"`（加 6 天后超过 9999 年） |
| S2-3 缺参数/格式错 | 不传；`startDate=2026-2-1`；`startDate=abc` | 400 | `message="日期必填，格式为 yyyy-MM-dd"` 或 `日期无效` |
| S2-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### S3. GET `/api/schedule/day`

- **认证**：登录
- **Query 必填**：`date`（`yyyy-MM-dd`）
- **响应 `data`（ScheduleDayVO）必含**：`date`、`total`、`completed`、`tasks`（`TaskVO[]`）
- 说明：只查 `planDate = date` 的任务，按任务默认排序；没有任务也返回 200 和空数组

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| S3-1 有任务的一天 | `?date={{today}}`（先确保今天有计划任务） | 200 | `date={{today}}`；`total=tasks.length`；`completed` 等于 `tasks` 中 `status="DONE"` 的数量 |
| S3-2 没任务的一天 | 选一个没有任务的日期（如 `2030-01-01`） | 200 | `total=0`，`completed=0`，`tasks=[]` |
| S3-3 缺参数/格式错 | 不传、`date=2026-2-1`、`date=abc` | 400 | `message` 含 `日期必填` 或 `日期无效` |
| S3-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### S4. GET `/api/schedule/unscheduled`

- **认证**：登录
- **Query 可选**：`page`、`pageSize`、`status`（`TODO/IN_PROGRESS/DONE`）
- **响应 `data`**：分页 `PageResult<TaskVO>`，只包含 `planDate` 为 `null` 的任务

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| S4-1 默认查询 | `GET /api/schedule/unscheduled` | 200 | 所有 `records[].planDate=null` |
| S4-2 状态筛选 | `?status=TODO` | 200 | 所有记录 `status="TODO"` 且 `planDate=null` |
| S4-3 分页参数非法 | `?pageSize=51`、`?status=BAD` | 400 | 分别提示 `pageSize 超出范围`、`status 枚举值无效` |
| S4-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

### N. 通知中心

> 通知不会凭空出现，测之前按“第二节第 4 点”造：建 `planDate=今天` 的任务、`deadline=明天` 的任务、`reminderDate=今天` 的任务，或完成一个任务。建议用一个新的临时任务来生成，避免影响已有数据。

#### N1. GET `/api/notifications`

- **认证**：登录
- **Query 可选**：`page`、`pageSize`、`isRead`（`true` / `false` / `0` / `1`）
- **响应 `data`**：分页 `PageResult<NotificationVO>`，每项必含 `id`、`taskId`、`type`、`title`、`content`、`isRead`、`readTime`、`createTime`；按 `createTime` 倒序、`id` 倒序

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| N1-1 默认查询 | `GET /api/notifications` | 200 | 只包含当前用户的通知；按时间倒序；每条 8 个字段都有 |
| N1-2 只看未读 | `?isRead=false` 或 `?isRead=0` | 200 | 所有记录 `isRead=false` |
| N1-3 只看已读 | `?isRead=true` 或 `?isRead=1` | 200 | 所有记录 `isRead=true`，且 `readTime` 非空 |
| N1-4 非法 isRead | `?isRead=maybe` | 400 | `message="isRead 无效"` |
| N1-5 分页越界 | `?pageSize=51` | 400 | `message="pageSize 超出范围"` |
| N1-6 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### N2. GET `/api/notifications/unread-count`

- **认证**：登录
- **请求参数**：无
- **响应 `data`**：`{ "count": 数字 }`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| N2-1 查未读数 | 带 `userToken` | 200 | `data.count` 是非负整数，且等于 N1 `isRead=false` 的 `total` |
| N2-2 造通知后增加 | 完成一个任务（T7 DONE）后再查 | 200 | `count` 比之前 +1 |
| N2-3 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### N3. GET `/api/notifications/{id}`

- **认证**：登录
- **路径参数**：`id`（从 N1 `records[].id` 里取，存到 `notificationId`）
- **响应 `data`**：`NotificationVO`
- 说明：查看详情**不会**自动标记已读，需要单独调 N4

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| N3-1 查自己的通知 | `GET /api/notifications/{{notificationId}}` | 200 | 8 个字段齐全；如果之前没读过，`isRead=false`、`readTime=null` |
| N3-2 他人通知 | 用 `user2Token` 查同一个 id | 403 | `message="无权执行此操作"` |
| N3-3 不存在 | 查 `999999999` | 404 | `message="资源不存在"` |
| N3-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### N4. PUT `/api/notifications/{id}/read`

- **认证**：登录
- **路径参数**：`id`
- **请求体**：无
- **响应 `data`**：`null`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| N4-1 标记单条已读 | 对新通知 `PUT /api/notifications/{{notificationId}}/read` | 200，`data=null` | 再调 N3：`isRead=true`，`readTime` 非空 |
| N4-2 重复标记（幂等） | 再调一次 | 200，`data=null` | `readTime` 与第一次相同（保留首次阅读时间） |
| N4-3 越权 | 用 `user2Token` 标记 `userToken` 的通知 | 403 | `message="无权执行此操作"` |
| N4-4 不存在 | 标记 `999999999` | 404 | `message="资源不存在"` |
| N4-5 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### N5. PUT `/api/notifications/read-all`

- **认证**：登录
- **请求体**：无
- **响应 `data`**：`{ "updatedCount": 数字 }`（本次实际从未读变已读的条数）

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| N5-1 全部已读 | 先造 2 条未读通知，再 `PUT /api/notifications/read-all` | 200 | `data.updatedCount` 等于本次未读数量（至少 2；按实际 N2 数量断言）；N2 变成 `count=0`；N1 中所有通知 `isRead=true`、`readTime` 非空 |
| N5-2 再次全部已读 | 立即再调一次 | 200 | `data.updatedCount=0` |
| N5-3 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

### R. 复盘管理

> 复盘分两类：`DAILY`（每日复盘，每人每天只能一条）和 `TASK`（事项复盘，可以关联任务，也可以不关联）。

#### R1. GET `/api/reviews`

- **认证**：登录
- **Query 可选**：

| 参数 | 类型/规则 | 说明 |
| --- | --- | --- |
| `page` / `pageSize` | 同通用分页 | 默认 1 / 10 |
| `reviewType` | `DAILY` / `TASK` | 类型筛选，非法值 400 |
| `startDate` / `endDate` | `yyyy-MM-dd` | 对 `reviewDate` 闭区间筛选；`startDate > endDate` 返回 400 |
| `keyword` | 字符串，≤200 | 匹配标题、背景、目标结果、实际结果、做得好的地方、存在的问题、经验总结、改进计划 |

- **响应 `data`**：分页 `PageResult<ReviewBriefVO>`，按 `reviewDate` 倒序 → `createTime` 倒序 → `id` 倒序
- `summary` 规则：依次从 `lessons → achievements → actualResult → problems → improvementPlan → background → targetResult` 找第一个非空文本；不超过 100 字原样返回，超过则前 99 字加 `…`；全为空则 `null`

| 用例 | 请求 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| R1-1 默认查询 | `GET /api/reviews` | 200 | 分页结构正确；记录按 `reviewDate` 倒序；每条 `ReviewBriefVO` 9 个字段都有 |
| R1-2 按类型筛选 | `?reviewType=DAILY`、`?reviewType=TASK` | 200 | 所有记录 `reviewType` 与筛选值一致 |
| R1-3 日期范围 | `?startDate={{today}}&endDate={{today}}` | 200 | 所有记录 `reviewDate={{today}}` |
| R1-4 关键词 | `?keyword=测试` | 200 | 返回记录的标题或正文包含关键词 |
| R1-5 非法参数 | `?reviewType=BAD`；`?startDate={{nextWeek}}&endDate={{today}}`；`keyword` 201 字；`pageSize=51` | 400 | 分别提示枚举无效、开始日期不能晚于结束日期、关键词过长、分页越界 |
| R1-6 只看自己 | 用 `user2Token` 查 | 200 | 看不到 `userToken` 的复盘 |
| R1-7 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### R2. POST `/api/reviews`

- **认证**：登录
- **请求体必填字段**：`reviewType`、`reviewDate`；当 `reviewType="TASK"` 时 `title` 也必填
- **请求体可选字段**：`title`、`taskId`、`achievements`、`actualResult`、`problems`、`lessons`、`improvementPlan`、`background`、`targetResult`
- **响应 `data`**：`ReviewDetailVO`

| 字段 | 必填 | 类型/规则 | 说明 |
| --- | --- | --- | --- |
| `reviewType` | 是 | `DAILY` / `TASK` | 复盘类型 |
| `reviewDate` | 是 | `yyyy-MM-dd` | 复盘日期 |
| `title` | TASK 必填 | 字符串 ≤200 | 每日复盘可以为空；事项复盘不能空白 |
| `taskId` | 否 | 正整数或 `null` | 仅事项复盘可关联，且必须是当前用户自己的任务；每日复盘必须 `null` |
| `background` | 仅 TASK | 字符串或 `null`，≤2000 | 每日复盘不能填非空内容 |
| `targetResult` | 仅 TASK | 字符串或 `null`，≤2000 | 每日复盘不能填非空内容 |
| `actualResult` | 否 | 字符串或 `null`，≤2000 | 每日复盘里表示“未完成事项” |
| `achievements` | 否 | 字符串或 `null`，≤2000 | 每日复盘里表示“今日完成” |
| `problems` | 否 | 字符串或 `null`，≤2000 | 每日复盘里表示“遇到的问题” |
| `lessons` | 否 | 字符串或 `null`，≤2000 | 每日复盘里表示“今日收获” |
| `improvementPlan` | 否 | 字符串或 `null`，≤2000 | 每日复盘里表示“改进方向” |

- 同一用户同一日期只能有一条 `DAILY` 复盘，重复创建返回 409；`TASK` 复盘同一天可以写多条。

| 用例 | 请求体 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| R2-1 创建每日复盘（最小） | `{"reviewType":"DAILY","reviewDate":"{{today}}","lessons":"今天学了接口测试"}` | 200 | 把 `id` 存到 `dailyId`；`title=null`、`taskId=null`、`summary="今天学了接口测试"`、`background/targetResult=null` |
| R2-2 重复每日复盘 | 同一天再创建一个 `DAILY` | 409 | `message="该日期已有每日复盘"` |
| R2-3 每日复盘带 taskId | `{"reviewType":"DAILY","reviewDate":"{{tomorrow}}","taskId":{{taskId}}}` | 400 | `message="每日复盘不使用关联任务、背景或目标结果"` |
| R2-4 每日复盘带背景/目标 | `{"reviewType":"DAILY","reviewDate":"{{tomorrow}}","background":"x"}` 或 `targetResult:"x"` | 400 | 同上 |
| R2-5 每日复盘带空白背景（边界） | `{"reviewType":"DAILY","reviewDate":"{{tomorrow}}","background":""}` | 200 | 空字符串算未填写，允许保存；创建后明天的每日复盘已存在 |
| R2-6 创建事项复盘 | `{"reviewType":"TASK","reviewDate":"{{today}}","title":"任务复盘","taskId":{{taskId}},"background":"背景","targetResult":"目标","actualResult":"结果","achievements":"做得好","problems":"问题","lessons":"经验","improvementPlan":"改进"}` | 200 | 事项复盘同一天可写多条；`reviewType="TASK"`，`title="任务复盘"`，`taskId={{taskId}}`，`taskTitle` 有值，`summary="经验"`（lessons 优先） |
| R2-7 事项复盘不关联任务 | `{"reviewType":"TASK","reviewDate":"{{today}}","title":"不关联事项复盘"}` | 200 | `taskId=null`、`taskTitle=null`，可以创建成功 |
| R2-8 事项复盘缺标题 | `{"reviewType":"TASK","reviewDate":"{{today}}"}`、`title=""`、`title="   "` | 400 | `message="请输入复盘标题"` |
| R2-9 关联任务不存在/别人的 | `taskId=999999999`；或用 `user2Token` 传 `userToken` 的任务 id | 400 | `message="关联任务不存在或不属于当前用户"` |
| R2-10 缺少必填字段 | 缺 `reviewType`、缺 `reviewDate`、`reviewDate=null` | 400 | `message` 含 `reviewType 枚举值无效` 或 `请选择复盘日期` |
| R2-11 日期非法 | `reviewDate="2026-2-1"`、`"2026-13-40"` | 400 | `message` 含 `reviewDate 日期格式应为 yyyy-MM-dd` 或 `reviewDate 日期无效` |
| R2-12 正文超长 | 任意一个文本字段 2001 个字符 | 400 | `message` 含对应字段名 |
| R2-13 未知字段 | 请求体多一个 `"mood":"good"` | 400 | `message="不支持的字段：mood"` |
| R2-14 summary 截断（进阶） | `lessons` 传 120 个字符 | 200 | `data.summary` 长度为 100，第 100 个字符是 `…`，前 99 个字符与原文一致 |
| R2-15 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### R3. GET `/api/reviews/{id}`

- **认证**：登录
- **路径参数**：`id`（存到 `reviewId` 或使用 `dailyId`）
- **响应 `data`（ReviewDetailVO）必含**：`id`、`reviewType`、`title`、`summary`、`reviewDate`、`taskId`、`taskTitle`、`createTime`、`updateTime`、`achievements`、`actualResult`、`problems`、`lessons`、`improvementPlan`、`background`、`targetResult`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| R3-1 查自己的复盘 | 带 `userToken` 查 `dailyId` | 200 | 16 个字段齐全，`reviewType="DAILY"`，`summary` 有值 |
| R3-2 他人复盘 | 用 `user2Token` 查同一个 id | 403 | `message="无权访问此复盘"` |
| R3-3 不存在 | 查 `999999999` | 404 | `message="复盘不存在或已删除"` |
| R3-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### R4. PATCH `/api/reviews/{id}`

- **认证**：登录
- **路径参数**：`id`
- **请求体**：可选，字段同 R2；未传字段保持原值，可空文本和 `taskId` 可传 `null` 清空
- **重要限制**：`reviewType` 不能修改，传不同的值返回 400 `复盘类型不可修改`（传相同的值允许）
- **响应 `data`**：`ReviewDetailVO`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| R4-1 局部更新内容 | 用 `dailyId` 调：`{"lessons":"更新后的收获"}` | 200 | `lessons` 变为新值，`reviewType`、`reviewDate` 不变；`summary` 变为新值 |
| R4-2 修改标题 | 对 `TASK` 复盘传 `{"title":"新复盘标题"}` | 200 | `title` 更新 |
| R4-3 尝试修改类型 | 对 `DAILY` 传 `{"reviewType":"TASK","title":"x"}` | 400 | `message="复盘类型不可修改"` |
| R4-4 传相同类型（边界） | 对 `DAILY` 传 `{"reviewType":"DAILY"}` | 200 | 允许，不报错 |
| R4-5 日期传 null | `{"reviewDate":null}` | 400 | `message="请选择复盘日期"` |
| R4-6 每日复盘改日期撞车 | 把当前 `dailyId` 的 `reviewDate` 改成 `{{tomorrow}}`（R2-5 已创建明天的 DAILY） | 409 | `message="该日期已有每日复盘"` |
| R4-7 每日复盘加背景/关联 | 对 `DAILY` 传 `{"background":"x"}` 或 `{"taskId":{{taskId}}}` | 400 | `message="每日复盘不使用关联任务、背景或目标结果"` |
| R4-8 事项复盘标题清空 | 对 `TASK` 传 `{"title":null}` 或 `{"title":"   "}` | 400 | `message="请输入复盘标题"` |
| R4-9 清空可空字段 | 对 `TASK` 传 `{"taskId":null,"background":null}` | 200 | 两个字段变为 `null`，`taskTitle` 变为 `null` |
| R4-10 空对象 | `{}` | 200 | 返回当前详情，不变 |
| R4-11 未知字段/超长 | `{"mood":"happy"}`；某文本 2001 字 | 400 | 分别提示不支持的字段 / 字段长度有误 |
| R4-12 越权/不存在 | 用 `user2Token` 改；改 `999999999` | 403 / 404 | 对应权限或不存在提示 |

---

#### R5. DELETE `/api/reviews/{id}`

- **认证**：登录
- **路径参数**：`id`
- **响应 `data`**：`null`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| R5-1 删除自己的复盘 | 选一个多余的事项复盘（避免删掉 `dailyId` 影响其他用例），`DELETE /api/reviews/{{reviewId}}` | 200，`data=null` | 再 R3 查询返回 404；R1 不再出现 |
| R5-2 越权 | 用 `user2Token` 删 `userToken` 的复盘 | 403 | `message="无权访问此复盘"` |
| R5-3 不存在/重复删除 | 删除 `999999999`，或再删刚删的 id | 404 | `message="复盘不存在或已删除"` |
| R5-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### R6. GET `/api/reviews/daily`

- **认证**：登录
- **Query 必填**：`date`（`yyyy-MM-dd`）
- **响应 `data`**：存在则返回 `ReviewDetailVO`；不存在时 **HTTP 200 且 `data: null`**（不是 404）
- 说明：只查当前登录用户自己的每日复盘，别人的日期查不到时同样返回 `data: null`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| R6-1 查存在的一天 | `?date={{today}}`（已有 `dailyId`） | 200 | `data.id={{dailyId}}`，`reviewType="DAILY"`，含完整详情字段 |
| R6-2 查不存在的一天 | `?date=2030-01-01` | 200 | `code=200`，`data=null` |
| R6-3 不传日期 | 不带 `date` 参数 | 400 | `message` 非空（缺少必填参数） |
| R6-4 日期格式错误 | `?date=2026-2-1`、`?date=abc` | 400 | `message="日期格式或范围无效"` |
| R6-5 只看自己的 | 用 `user2Token` 查 `{{today}}` | 200 | `data=null`（除非 user2 自己也写了当天 DAILY） |
| R6-6 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### R7. GET `/api/reviews/daily/related-tasks`

- **认证**：登录
- **Query 必填**：`date`（`yyyy-MM-dd`）
- **响应 `data`（ReviewTasksVO）必含**：`planned`、`completed`、`unfinished`、`createdToday`，四个都是 `TaskVO[]`

各数组含义：

| 字段 | 包含的任务 |
| --- | --- |
| `planned` | `planDate = date` 的任务 |
| `completed` | `completeTime` 落在 `[date 00:00:00, date+1天 00:00:00)` 的任务（即当天完成的任务） |
| `unfinished` | `planDate = date` 且 `status != "DONE"` 的任务 |
| `createdToday` | `createTime` 落在 `[date 00:00:00, date+1天 00:00:00)` 的任务（即当天创建的任务） |

每个列表内部按任务默认排序。用来写每日复盘时辅助带出当天相关任务。

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| R7-1 有数据时查询 | 先准备：任务 A `planDate=今天` 且未完成；任务 B `planDate=今天` 并已完成（今天完成）；任务 C 今天创建、不设计划日期；再 `?date={{today}}` | 200 | 四个键都是数组；`planned` 包含 A、B；`unfinished` 包含 A 但不包含 B；`completed` 包含 B；`createdToday` 包含今天新建的任务 C |
| R7-2 没有数据的日期 | `?date=2030-01-01` | 200 | 四个键都存在，四个数组都是 `[]` |
| R7-3 缺日期/格式错 | 不传 `date`；`date=2026-2-1`；`date=abc` | 400 | 缺少参数 400；格式错误提示 `日期格式或范围无效` |
| R7-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

### D. 工作台

#### D1. GET `/api/dashboard/summary`

- **认证**：登录
- **请求参数**：无
- **响应 `data` 必含**：`todayTodoCount`、`todayDoneCount`、`overdueCount`、`todayCompletionRate`、`todayTasks`、`upcomingTasks`、`todayReview`、`unreadNotificationCount`、`latestNotifications`

字段口径：

| 字段 | 说明 |
| --- | --- |
| `todayTodoCount` | 今天该做的未完成任务数：`planDate = 今天` 或 `deadline = 今天`，且状态不是 `DONE` |
| `todayDoneCount` | 今天完成的任务数：`completeTime` 在今天 |
| `overdueCount` | 已逾期未完成：`deadline < 今天` 且 `status != "DONE"` |
| `todayCompletionRate` | 今日完成率（1 位小数）：分子是今天完成数；分母是“计划今天 / 截止今天 / 今天完成”的任务并集数量；分母为 0 时返回 `0.0` |
| `todayTasks` | `planDate = 今天` 或 `deadline = 今天` 的任务（`TaskVO[]`） |
| `upcomingTasks` | 未完成且 `deadline >= 今天` 的任务，按截止日期升序、优先级降序、id 降序，最多 5 条 |
| `todayReview` | `{ exists: 布尔值, reviewId: 数字或 null, summary: 字符串或 null }`，对应当天 `DAILY` 复盘 |
| `unreadNotificationCount` | 未读通知数量，与 N2 一致 |
| `latestNotifications` | 最新 3 条通知（`NotificationVO[]`），按创建时间倒序、id 倒序 |

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| D1-1 初始工作台 | 用全新的临时用户（还没建任务/复盘/通知）请求 | 200 | `todayTodoCount=0`，`todayDoneCount=0`，`overdueCount=0`，`todayCompletionRate=0.0`，`todayTasks=[]`，`upcomingTasks=[]`，`todayReview.exists=false` 且 `reviewId=null`、`summary=null`，`unreadNotificationCount=0`，`latestNotifications=[]` |
| D1-2 创建今日任务 | 建两个 `planDate=今天` 的未完成任务（不设截止日期或其他提醒） | 200 | `todayTodoCount=2`，`todayTasks` 包含这两条；未读数增加（TODAY_TASK 通知）；`latestNotifications` 最多 3 条 |
| D1-3 完成一个今日任务 | 把其中一个改成 `DONE` | 200 | `todayTodoCount=1`，`todayDoneCount=1`，`todayCompletionRate=50.0`；通知未读数再 +1（TASK_DONE） |
| D1-4 创建今日复盘 | 当天写一条 `DAILY` 复盘 | 200 | `todayReview.exists=true`，`todayReview.reviewId` 等于复盘 id，`summary` 等于 R2 规则算出的摘要 |
| D1-5 逾期任务 | 新建任务 `{"title":"逾期任务","deadline":"{{yesterday}}"}`（不传 `planDate`，创建接口允许 `deadline` 早于今天） | 200 | 创建成功后工作台 `overdueCount` 比之前 +1；同时会生成一条 `OVERDUE` 逾期通知 |
| D1-6 upcoming 上限 | 建多个 `deadline >= 今天` 的未完成任务（超过 5 个） | 200 | `upcomingTasks.length <= 5`，按截止日期升序 |
| D1-7 未登录 | 不带 Token | 401 | `message="请先登录"` |

> `deadline={{yesterday}}` 的任务创建后会进入 `overdueCount`，同时按 `overdueReminderEnabled` 开关生成 `OVERDUE` 通知（标题 `任务已逾期`），未读数也会 +1。

---

### ST. 数据统计

#### ST1. GET `/api/statistics/overview`

- **认证**：登录
- **请求参数**：无
- **响应 `data` 必含**：`totalCount`、`doneCount`、`todoCount`、`inProgressCount`、`overdueCount`、`completionRate`
- 口径：`totalCount` 是全部任务数；`doneCount/todoCount/inProgressCount` 按状态统计；`overdueCount` 是未完成且 `deadline < 今天` 的任务；`completionRate` = `doneCount / totalCount * 100`，保留 1 位小数（四舍五入），没有任务时返回 `0.0`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| ST1-1 空数据总览 | 用全新的临时用户请求 | 200 | 所有计数都是 0，`completionRate=0.0` |
| ST1-2 有任务后统计 | 建 3 个任务，1 个设为 `DONE`，另外 2 个保持 `TODO` | 200 | `totalCount=3`，`doneCount=1`，`todoCount=2`，`inProgressCount=0`，`completionRate=33.3` |
| ST1-3 进行中与逾期 | 把其中一个 TODO 改成 `IN_PROGRESS`；另建一个 `deadline={{yesterday}}` 的未完成任务 | 200 | `inProgressCount` +1，`overdueCount` ≥1，`totalCount` 相应 +1 |
| ST1-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### ST2. GET `/api/statistics/task-trend`

- **认证**：登录
- **Query 可选**：`dimension`，取值 `day`（默认）、`week`、`month`；其他值返回 400
- **响应 `data`**：数组，每项必含 `period`、`startDate`、`endDate`、`completedCount`
- 规则：
  - `day`：近 7 天（含今天），`period` 为 `yyyy-MM-dd`，共 7 项
  - `week`：近 8 个自然周（周一为一周开始），`period` 为 ISO 周 `yyyy-Www`，共 8 项
  - `month`：近 6 个月（含本月），`period` 为 `yyyy-MM`，共 6 项
  - 均按时间升序，没有完成任务的区间补 0；`completedCount` 按 `completeTime` 落在 `[startDate 00:00:00, endDate+1天 00:00:00)` 统计

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| ST2-1 默认按天 | `GET /api/statistics/task-trend` 或不传 `dimension` | 200 | 长度 7；`period` 为日期且升序；最后一项的 `period` 是今天；所有 `startDate/endDate` 相邻 |
| ST2-2 按周 | `?dimension=week` | 200 | 长度 8；`period` 匹配 `^\d{4}-W\d{2}$`；`startDate` 是周一；升序 |
| ST2-3 按月 | `?dimension=month` | 200 | 长度 6；`period` 匹配 `^\d{4}-\d{2}$`；最后一项是当前月份；升序 |
| ST2-4 完成任务的计数 | 完成一个今天完成的任务后查 `dimension=day` | 200 | 最后一项（今天）`completedCount` +1；`week`/`month` 对应当前区间也 +1 |
| ST2-5 非法 dimension | `?dimension=year`、`?dimension=bad` | 400 | `message="dimension 必须为 day、week 或 month"` |
| ST2-6 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### ST3. GET `/api/statistics/priority-distribution`

- **认证**：登录
- **请求参数**：无
- **响应 `data`**：固定 4 项的数组，顺序为 `URGENT`、`HIGH`、`MEDIUM`、`LOW`；每项必含 `priority`、`count`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| ST3-1 初始分布 | 用全新临时用户请求 | 200 | 长度 4；`priority` 依次为 `URGENT/HIGH/MEDIUM/LOW`；所有 `count=0` |
| ST3-2 创建不同优先级任务 | 分别建 `URGENT`、`HIGH`、`HIGH`、`LOW` 4 个任务 | 200 | `URGENT.count=1`，`HIGH.count=2`，`MEDIUM.count=0`，`LOW.count=1`，总和等于任务总数 |
| ST3-3 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### ST4. GET `/api/statistics/reviews`

- **认证**：登录
- **请求参数**：无
- **响应 `data` 必含**：`totalCount`、`dailyCount`、`taskCount`、`recentReviews`（`ReviewBriefVO[]`，最多 5 条）、`dateDistribution`（`[{ date, count }]`，固定 30 条）
- 规则：`dateDistribution` 是今天往前 30 天（含今天）每天的 `DAILY` 复盘数量，按日期升序补 0；`recentReviews` 按 `reviewDate` 倒序、`createTime` 倒序、`id` 倒序取前 5 条

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| ST4-1 初始统计 | 用全新临时用户请求 | 200 | 三个计数都是 0，`recentReviews=[]`；`dateDistribution.length=30`，所有 `count=0`；最后一项 `date={{today}}` |
| ST4-2 创建复盘后统计 | 创建 1 条今天 `DAILY`、1 条 `TASK` 复盘后请求 | 200 | `totalCount=2`，`dailyCount=1`，`taskCount=1`；`dateDistribution` 最后一项 `count=1`；`recentReviews` 包含这 2 条，且每条 9 个 Brief 字段都有 |
| ST4-3 recentReviews 上限 | 再创建超过 5 条复盘（不同日期或 TASK）后请求 | 200 | `recentReviews.length <= 5`；只返回最近的 5 条 |
| ST4-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

### AD. 管理员

> 以下接口都需要 `adminToken`；用 `userToken` 调用应返回 403，用无 Token 调用应返回 401。

#### AD1. GET `/api/admin/users`

- **认证**：管理员（ADMIN）
- **Query 可选**：

| 参数 | 类型/规则 | 说明 |
| --- | --- | --- |
| `page` | 整数，≥1，默认 1 | 页码 |
| `pageSize` | 整数，1~50，默认 10 | 每页条数 |
| `keyword` | 字符串 | 按用户名或昵称做包含查询（`%`、`_` 按普通字符处理），自动去除首尾空格 |
| `status` | `0` 或 `1` | 0=禁用，1=正常；其他值 400 |

- **响应 `data`**：分页 `PageResult<UserVO>`，按 `createTime` 倒序、`id` 倒序；每项含 `id`、`username`、`nickname`、`avatar`、`role`、`status`、`createTime`（不返回密码）

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| AD1-1 管理员查列表 | 带 `adminToken`：`GET /api/admin/users` | 200 | 分页结构正确；包含 `admin` 和 `demo`；所有用户对象都没有 `password` 字段 |
| AD1-2 关键词搜索 | `?keyword=demo`、`?keyword=tf_a` | 200 | 每条记录的 `username` 或 `nickname` 包含关键词 |
| AD1-3 按状态筛选 | `?status=1`；`?status=0` | 200 | `?status=1` 时所有记录 `status=1`；`?status=0` 时返回 200，记录（可能为空数组）都满足 `status=0` |
| AD1-4 非法状态 | `?status=2`、`?status=abc` | 400 | `message` 含 `status 超出范围` 或 `status 必须为整数` |
| AD1-5 分页越界 | `?pageSize=51` | 400 | `message="pageSize 超出范围"` |
| AD1-6 普通用户越权 | 带 `userToken` 请求 | 403 | `message="无权执行此操作"` |
| AD1-7 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### AD2. GET `/api/admin/users/{id}`

- **认证**：管理员
- **路径参数**：`id`（用户 ID）
- **响应 `data`**：`UserVO`

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| AD2-1 查存在的用户 | 带 `adminToken` 查 `tf_a_1225` 的 id（可从 A1 注册返回或 AD1 列表里拿） | 200 | 返回该用户的 `id`、`username`、`nickname`、`avatar`、`role`、`status`、`createTime` |
| AD2-2 用户不存在 | `GET /api/admin/users/999999999` | 404 | `message="用户不存在"` |
| AD2-3 普通用户越权 | 带 `userToken` 调 | 403 | `message="无权执行此操作"` |
| AD2-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

#### AD3. PATCH `/api/admin/users/{id}/status`

- **认证**：管理员
- **路径参数**：`id`
- **请求体必填字段**：`status`（只接受 JSON 整数 `0` 或 `1`）
- **响应 `data`**：更新后的 `UserVO`
- 注意：不能把管理员自己禁用，返回 400；重复设置相同状态是幂等的，返回 200

| 字段 | 必填 | 类型/规则 |
| --- | --- | --- |
| `status` | 是 | JSON 整数，只能是 `0`（禁用）或 `1`（正常） |

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| AD3-1 禁用普通用户 | 带 `adminToken`：`PATCH /api/admin/users/{{tempUserId}}/status`，`{"status":0}`（`tempUserId` 是 A1-2 注册的 `tf_b_1225` 的 id） | 200 | `data.status=0`；AD1 `?status=0` 能查到该用户 |
| AD3-2 被禁用用户的旧 Token 失效（联动） | 用 `tf_b_1225` 之前拿到的 `user2Token` 调 `GET /api/users/me` | 401 | `message="账号已被禁用，请重新登录"` |
| AD3-3 被禁用用户重新登录 | 用 `tf_b_1225` 账号密码调 A2 | 403 | `message="账号已被禁用，请联系管理员"` |
| AD3-4 重复禁用（幂等） | 再传 `{"status":0}` | 200 | `data.status=0`，不报错 |
| AD3-5 恢复启用 | `{"status":1}` | 200 | `data.status=1`；之后被禁用用户重新登录能成功；之前未过期的旧 Token 也恢复可用 |
| AD3-6 禁用自己 | 用 `adminToken` 调 `PATCH /api/admin/users/{{adminId}}/status`（admin 的 id 从 AD1 找），`{"status":0}` | 400 | `message="管理员不能禁用自己"` |
| AD3-7 状态值非法 | `{}`；`{"status":null}`；`{"status":"0"}`；`{"status":true}`；`{"status":2}`；`{"status":1.0}` | 400 | 分别提示 `status 必填`、`status 必须为整数`、`status 必须为 0 或 1` |
| AD3-8 多余字段 | `{"status":1,"role":"ADMIN"}` | 400 | `message="不支持的字段：role"` |
| AD3-9 用户不存在 | 调 `/api/admin/users/999999999/status` | 404 | `message="用户不存在"` |
| AD3-10 普通用户越权 | 用 `userToken` 调任意用户的状态 | 403 | `message="无权执行此操作"` |

---

#### AD4. GET `/api/admin/statistics`

- **认证**：管理员
- **请求参数**：无
- **响应 `data` 必含**：`userTotal`、`userEnabledCount`、`userDisabledCount`、`taskTotalCount`、`reviewTotalCount`（都是数字）

| 用例 | 请求/条件 | 预期结果 | 关键断言 |
| --- | --- | --- | --- |
| AD4-1 管理员查平台统计 | 带 `adminToken` | 200 | 5 个字段都有；`userEnabledCount + userDisabledCount = userTotal`；各值 ≥ 0 |
| AD4-2 禁用用户后变化 | 禁用 `tf_b_1225` 后再查；然后恢复启用再查 | 200 | 禁用后 `userDisabledCount` +1、`userEnabledCount` -1；`userTotal` 不变；恢复后还原 |
| AD4-3 普通用户越权 | 带 `userToken` | 403 | `message="无权执行此操作"` |
| AD4-4 未登录 | 不带 Token | 401 | `message="请先登录"` |

---

## 六、通用异常与收尾用例

这些用例用到任意接口，放在最后跑一遍即可：

| 用例 | 请求 | 预期结果 |
| --- | --- | --- |
| G-1 方法不支持 | 公开接口 `GET /api/auth/login`；或带 `userToken` 调 `PUT /api/tasks` | 405，`code=405`，`message="请求方法不受支持"` |
| G-2 Content-Type 不支持 | `POST /api/auth/login`，`Content-Type: text/plain`，请求体是 JSON 文本 | 415，`code=415`，`message="请求体格式不受支持"` |
| G-3 请求体缺失 | `POST /api/auth/login`，不带请求体 | 400，`message="请求体缺失或 JSON 格式有误"` |
| G-4 JSON 写错 | `POST /api/auth/login`，请求体 `{bad` | 400，`message="请求体缺失或 JSON 格式有误"` |
| G-5 未登录访问受保护接口 | 不带 Token 调 `GET /api/tasks`、`GET /api/dashboard/summary` 等 | 401，`message="请先登录"` |
| G-6 过期/伪造 Token | `Authorization: Bearer abc.def.ghi` 调 `GET /api/users/me` | 401，`message="登录状态已失效，请重新登录"` |
| G-7 普通用户访问管理员接口 | 带 `userToken` 调 `GET /api/admin/users` | 403，`message="无权执行此操作"` |
| G-8 路径 ID 非数字 | `GET /api/tasks/abc`、`DELETE /api/categories/abc` | 400，`message` 非空 |
| G-9 乱填查询参数 | 在 T1 里传 `status=BAD`、`page=0` 等 | 400，见各接口用例 |
| G-10 端点不存在 | `GET /api/not-exist`（带 Token） | 404，`message="资源不存在"` |

收尾检查：

1. P2 设置恢复默认（4 个提醒开关 `true`，`defaultTaskView="LIST"`）。
2. AD3 把临时测试用户恢复为 `status=1`，不要留禁用账号。
3. 确认没有改过 `demo`、`admin` 的密码和状态。
4. 测试过程中删除自己创建的临时任务、分类、复盘；临时账号虽然没有删除接口，但用户名带 `tf_` 前缀，不影响演示数据。

---

## 七、Apifox 使用小技巧

1. **目录结构建议**：
   ```
   TaskFlow
   ├─ 00 公共/登录准备
   ├─ 01 认证与个人（A）
   ├─ 02 设置（P）
   ├─ 03 分类（C）
   ├─ 04 任务（T）
   ├─ 05 日程（S）
   ├─ 06 通知（N）
   ├─ 07 复盘（R）
   ├─ 08 工作台（D）
   ├─ 09 统计（ST）
   ├─ 10 管理员（AD）
   └─ 11 通用异常
   ```
   在“TaskFlow”目录统一设置前置脚本（日期变量）和公共请求头；在“管理员（AD）”目录额外覆盖请求头为 `adminToken`。

2. **环境变量自动提取**：
   - 登录请求后置脚本写 `userToken` / `adminToken`；
   - T3 创建任务后在“后置操作 → 提取变量”里用 JSONPath `$.data.id` 存到 `taskId`；
   - C2 创建分类后 `$.data.id` 存到 `categoryId`；
   - R2 创建复盘后 `$.data.id` 存到 `reviewId` 或 `dailyId`；
   - N1 列表后取 `$.data.records[0].id` 存到 `notificationId`。

3. **断言优先检查 4 件事**：HTTP 状态码、`code`、`message`、响应必含字段。成功用例再补业务字段断言（例如 `priority`、`status`、`summary`、`updatedCount`）。

4. **测试顺序会影响结果**：通知未读数、工作台计数、统计数字都是累积的，建议先测无副作用的查询，再测创建/完成类用例，最后测删除类用例；每轮完整回归前最好用一个**新的临时用户**，这样统计、工作台、通知的期望值最好算。

5. **日期相关用例**：`today`、`tomorrow`、`yesterday`、`nextWeek` 都来自前置脚本，切换日期时不要手写死日期，跨天时重跑前置脚本即可。
