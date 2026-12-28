# TaskFlow 分模块用例图

## 批次 7 页面映射修订（2026-12-22）

管理员“查询用户信息、管理账号状态”对应 P12 `/pages/admin/users`（AD1～AD3）；“查看平台基础统计”独立对应新增 P13 `/pages/admin/statistics`（AD4）。P11 分设两个入口，总页面数 14。用例权限不变，本修订替代原页面合并描述。


TaskFlow 的账号角色为普通用户（`USER`）和管理员（`ADMIN`）。各图中的「登录用户」包含这两个角色，个人业务数据按账号隔离。「访客」表示未登录状态。用例图的实线表示参与者可执行的操作，图中的虚线表示满足标注条件时可执行的关联操作。

## 1. 认证与个人中心

```mermaid
flowchart LR
    Visitor["访客"]
    User["登录用户（普通用户 / 管理员）"]

    subgraph Module["TaskFlow · 认证与个人中心"]
        Register(["注册普通账号"])
        Login(["账号密码登录"])
        Profile(["查看和编辑个人资料"])
        Password(["修改密码"])
        Preferences(["设置提醒开关和默认任务视图"])
        Logout(["退出登录"])
    end

    Visitor --- Register
    Visitor --- Login
    User --- Profile
    User --- Password
    User --- Preferences
    User --- Logout
```

- 访客在登录页切换到注册表单。注册成功后返回登录表单，新账号的角色为普通用户。
- 登录用户在「我的」页面可以修改昵称、选择预设头像，并设置提醒总开关、提醒子开关以及任务页的默认列表或看板视图。
- 修改密码成功或确认退出后，客户端清除登录信息并返回登录页。[接口清单 §3、§11](TaskFlow-接口契约文档.md)

## 2. 任务与分类管理

```mermaid
flowchart LR
    User["登录用户（普通用户 / 管理员）"]

    subgraph Module["TaskFlow · 任务与分类管理"]
        Create(["创建任务"])
        Browse(["搜索和筛选任务、切换列表或看板"])
        Detail(["查看任务详情和状态历史"])
        Edit(["编辑任务、快捷修改优先级"])
        Status(["更新任务状态"])
        Delete(["删除任务"])
        Category(["查看、新增、编辑和删除任务分类"])
    end

    User --- Create
    User --- Browse
    User --- Detail
    User --- Edit
    User --- Status
    User --- Delete
    User --- Category
```

- 用户可以从工作台、任务页或日程页创建任务，并设置分类、优先级、计划日期、截止日期与自定义提醒日期。新建任务默认进入「待处理」。
- 「待处理」「进行中」「已完成」可以互相切换。切换生效时记录状态历史。进入「已完成」时记录完成时间并生成完成通知，从「已完成」回退时清空完成时间。
- 用户从「我的」页面管理自己的任务分类。删除分类会解除其与任务的关联，任务仍保留。[接口清单 §4、§5](TaskFlow-接口契约文档.md)

## 3. 日程规划

```mermaid
flowchart LR
    User["登录用户（普通用户 / 管理员）"]

    subgraph Module["TaskFlow · 日程规划"]
        Calendar(["查看日、周、月日程"])
        Day(["查看指定日期的任务与完成情况"])
        Unscheduled(["查看未安排任务"])
        Plan(["安排任务或调整计划日期"])
        Unplan(["移回未安排"])
    end

    User --- Calendar
    User --- Day
    User --- Unscheduled
    User --- Plan
    User --- Unplan
```

- 日历按任务的计划日期归集，用户可在周视图或月视图中选中一天，查看当天任务与完成情况。截止日期用于判断到期或逾期。
- 用户可为未安排任务补填计划日期，也可调整已有日程。清空计划日期后，任务回到「未安排」列表。任务同时设有计划日期和截止日期时，计划日期须在截止日当天或之前。[交互设计说明 §6.5](TaskFlow-移动端页面与交互设计说明.md)

## 4. 任务提醒与通知中心

```mermaid
flowchart LR
    User["登录用户（普通用户 / 管理员）"]

    subgraph Module["TaskFlow · 任务提醒与通知中心"]
        ReminderDate(["为任务设置自定义提醒日期"])
        Browse(["查看和筛选通知"])
        Detail(["查看通知详情"])
        Read(["将单条通知标记为已读"])
        ReadAll(["将通知全部标记为已读"])
        OpenTask(["跳转至关联任务详情"])
    end

    User --- ReminderDate
    User --- Browse
    User --- Detail
    User --- ReadAll
    Browse -.->|打开未读通知| Read
    Detail -.->|查看未读通知| Read
    Browse -.->|点击关联任务仍存在的通知| OpenTask
    Detail -.->|关联任务仍存在且点击查看任务| OpenTask
```

- 系统按计划日期、截止日期、提醒设置以及任务状态生成今日任务、即将到期、逾期或自定义提醒。任务进入「已完成」时生成完成通知，并取消尚未触发的提醒。
- 用户可从工作台进入通知中心，按已读状态筛选并查看通知。打开未读通知会将其标记为已读，用户也可一次性清除未读状态。
- 点击有关联任务的通知可以进入任务详情。任务已删除时，用户仍可查看通知全文。[交互设计说明 §6.6](TaskFlow-移动端页面与交互设计说明.md) · [需求分析决议记录 #5、#13、#14、#29–#31](TaskFlow-需求分析决议记录.md)

## 5. 复盘管理

```mermaid
flowchart LR
    User["登录用户（普通用户 / 管理员）"]

    subgraph Module["TaskFlow · 复盘管理"]
        Daily(["填写每日复盘"])
        DayTasks(["查看当天任务记录作为参考"])
        Item(["填写事项复盘"])
        LinkTask(["关联一项个人任务"])
        Browse(["搜索和筛选复盘、查看详情"])
        Edit(["编辑或删除既有复盘"])
    end

    User --- Daily
    User --- Item
    User --- Browse
    User --- Edit
    Daily -.->|需要参考当天记录时| DayTasks
    Item -.->|需要关联任务时| LinkTask
```

- 每日复盘可从工作台或复盘页进入。同一用户同一日期最多保存一条，选中已有复盘的日期时可进入原记录编辑。新建时可参考当天计划、完成、未完成和创建的任务。
- 事项复盘可从复盘页或任务详情进入。用户可以单独记录，也可关联自己的一项任务。从任务详情进入时默认选中该任务，保存后可在该任务的详情页查看已关联的事项复盘。
- 用户可按类型、日期或关键词查找自己的复盘，并在详情页编辑或删除记录。[交互设计说明 §6.7、§6.8](TaskFlow-移动端页面与交互设计说明.md) · [接口清单 §8](TaskFlow-接口契约文档.md)

## 6. 工作台与个人统计

```mermaid
flowchart LR
    User["登录用户（普通用户 / 管理员）"]

    subgraph Module["TaskFlow · 工作台与个人统计"]
        Dashboard(["查看今日待办、即将到期任务和完成率"])
        Summary(["查看今日复盘摘要与最新通知"])
        TaskStats(["查看任务总览、完成率与优先级分布"])
        Trend(["按日、周或月查看任务完成趋势"])
        ReviewStats(["查看复盘次数、分布和最近记录"])
    end

    User --- Dashboard
    User --- Summary
    User --- TaskStats
    User --- Trend
    User --- ReviewStats
```

- 工作台按计划日期或截止日期归集今日任务，按任务去重。今日已完成按实际完成日期计入，工作台还展示今日复盘摘要与未读通知数。
- 用户可从工作台统计卡片或「我的」进入数据统计页。任务总览展示当前完成率、逾期数与优先级分布。完成趋势可以查看近 7 天、近 8 周或近 6 个月。
- 复盘统计展示每日复盘和事项复盘的次数、最近记录，以及近 30 天的每日复盘分布。[接口清单 §9、§10](TaskFlow-接口契约文档.md)

## 7. 管理员用户管理

```mermaid
flowchart LR
    Admin["管理员（ADMIN）"]

    subgraph Module["TaskFlow · 管理员用户管理"]
        Browse(["查询用户列表、按账号或昵称搜索"])
        Detail(["查看用户账号详情"])
        Status(["启用或禁用其他账号"])
        Stats(["查看平台汇总统计"])
    end

    Admin --- Browse
    Admin --- Detail
    Admin --- Status
    Admin --- Stats
```

- 管理员从「我的」进入「用户管理」，可以按账号、昵称和账号状态查询用户，再查看指定账号详情。
- 管理员可在二次确认后启用或禁用其他普通用户及管理员账号。禁用即时生效，已登录账号在下一次受保护请求时退出登录。在用户管理页，当前登录账号只提供查看操作。
- 平台统计展示用户总数、启用及禁用账号数，以及平台任务和复盘总数。个人任务、复盘、分类和通知的归属校验同样适用于管理员。[接口清单 §1、§12](TaskFlow-接口契约文档.md) · [交互设计说明 §6.10](TaskFlow-移动端页面与交互设计说明.md)

## 核心业务串联

```mermaid
flowchart TD
    Create["创建任务"] --> Plan["安排任务日期和所需提醒"]
    Plan --> Execute["执行任务并更新状态"]
    Execute --> Done["标记任务为已完成"]
    Plan -->|满足提醒条件时| Reminder["系统生成站内提醒"]
    Done --> Receipt["系统记录完成时间并生成完成通知"]
    Reminder --> Read["用户查看通知，可进入关联任务"]
    Receipt --> Read
    Done -->|可选| ItemReview["填写事项复盘，可关联任务"]
    Done -->|可选| DailyReview["填写每日复盘，可参考当天任务"]
    ItemReview --> Stats["查看个人任务与复盘统计"]
    DailyReview --> Stats
    Done --> Stats
```

这是一条典型的个人任务管理路径。任务可以先留在「未安排」，也可以从「待处理」直接标记为「已完成」。提醒由系统按条件触发，用户可在不同阶段查看。两种复盘都可独立填写，任务与复盘的数据分别汇入个人统计。[交互设计说明 §6](TaskFlow-移动端页面与交互设计说明.md)
