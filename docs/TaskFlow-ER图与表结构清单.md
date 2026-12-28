# TaskFlow ER 图与表结构清单

本清单以建表脚本 `schema.sql` 为准，覆盖 `taskflow` 数据库的 8 张表。数据库使用 MySQL 8.0.16+、InnoDB 和 `utf8mb4`。ER 图展示主键、外键和关键字段，后续清单列出全部字段的类型、可空性、约束和含义。[建表脚本](../sql/schema.sql) · [数据库设计草案](TaskFlow-数据库设计草案.md)

## 1. ER 图

```mermaid
erDiagram
    sys_user ||..o{ task_category : "拥有分类"
    sys_user ||..o{ task : "拥有任务"
    sys_user ||..o{ sys_notification : "接收通知"
    sys_user ||..o{ task_reminder : "拥有提醒"
    sys_user ||..o{ task_status_log : "拥有状态记录"
    sys_user ||..o{ review : "撰写复盘"
    sys_user ||..o| user_setting : "对应个人设置"

    task_category |o..o{ task : "归类任务"
    task ||..o{ task_reminder : "产生提醒记录"
    task ||..o{ task_status_log : "产生状态记录"
    task |o..o{ sys_notification : "关联通知"
    task |o..o{ review : "关联事项复盘"
    sys_notification |o..o{ task_reminder : "被提醒记录引用"

    sys_user {
        BIGINT id PK "用户 ID"
        VARCHAR(50) username UK "登录账号"
        VARCHAR(20) role "账号角色"
        TINYINT status "账号状态"
    }
    task_category {
        BIGINT id PK "分类 ID"
        BIGINT user_id FK "所属用户"
        VARCHAR(50) name "分类名称"
        INT sort_order "排序值"
    }
    task {
        BIGINT id PK "任务 ID"
        BIGINT user_id FK "所属用户"
        BIGINT category_id FK "可选分类"
        VARCHAR(200) title "任务名称"
        VARCHAR(20) priority "优先级"
        VARCHAR(20) status "任务状态"
        DATE plan_date "计划日期"
        DATE deadline "截止日期"
        DATE reminder_date "自定义提醒日期"
        DATETIME complete_time "完成时间"
    }
    sys_notification {
        BIGINT id PK "通知 ID"
        BIGINT user_id FK "接收用户"
        BIGINT task_id FK "可选的跳转目标"
        VARCHAR(30) type "通知类型"
        TINYINT is_read "已读状态"
    }
    task_reminder {
        BIGINT id PK "提醒记录 ID"
        BIGINT task_id FK "关联任务"
        BIGINT user_id FK "所属用户"
        BIGINT notification_id FK "可选的通知引用"
        VARCHAR(30) reminder_type "提醒类型"
        DATE target_date "业务目标日期"
        DATE remind_date "应触发日期"
        VARCHAR(20) status "触发状态"
    }
    task_status_log {
        BIGINT id PK "日志 ID"
        BIGINT task_id FK "关联任务"
        BIGINT user_id FK "所属用户"
        VARCHAR(20) from_status "变更前状态"
        VARCHAR(20) to_status "变更后状态"
        DATETIME create_time "变更时间"
    }
    review {
        BIGINT id PK "复盘 ID"
        BIGINT user_id FK "所属用户"
        BIGINT task_id FK "事项复盘可选关联"
        VARCHAR(20) review_type "复盘类型"
        DATE review_date "复盘日期"
        DATE daily_key "每日复盘唯一键的组成列"
    }
    user_setting {
        BIGINT id PK "设置 ID"
        BIGINT user_id FK, UK "所属用户"
        TINYINT reminder_enabled "提醒总开关"
        VARCHAR(20) default_task_view "默认任务视图"
    }
```

- `PK` 表示主键，`FK` 表示外键，`UK` 表示图中的单列唯一键。复合唯一键在对应的字段表下列出。各表以自己的 `id` 为主键，因此外键关系使用虚线表示非标识关系。
- 关系基数按建表约束绘制。每条设置记录必须属于一个用户，`user_setting.user_id` 唯一，因此一个用户在库中最多有一条设置记录。应用在注册时一并初始化该记录。
- 每条提醒记录可以引用零条或一条通知。`task_reminder.notification_id` 可空且允许重复，因此数据库允许一条通知被多条提醒记录引用。业务在一次成功触发时生成一条通知并回填其 ID。[建表脚本](../sql/schema.sql) · [数据库设计草案 §4.1](TaskFlow-数据库设计草案.md) · [接口清单 A1](TaskFlow-接口契约文档.md)

## 2. 表结构清单

外键标注中的 `CASCADE` 表示删除被引用记录时级联删除当前记录，`SET NULL` 表示保留当前记录并清空外键。「可空」列描述数据库约束，具体业务校验在对应表下说明。所有 `DATETIME` 字段采用 `Asia/Shanghai` 的本地时间口径。[数据库设计草案 §4.6](TaskFlow-数据库设计草案.md)

### 2.1 `sys_user` 用户账号

| 字段 | MySQL 类型 | 可空 | 键、默认值或约束 | 含义 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | 否 | PK，自增 | 用户 ID |
| `username` | `VARCHAR(50)` | 否 | UK | 登录账号 |
| `password` | `VARCHAR(100)` | 否 | — | BCrypt 密码哈希 |
| `nickname` | `VARCHAR(50)` | 否 | 默认空字符串 | 用户昵称 |
| `avatar` | `VARCHAR(255)` | 是 | — | 预设头像资源路径，空值使用默认头像 |
| `role` | `VARCHAR(20)` | 否 | 默认 `USER` | `USER` 普通用户、`ADMIN` 管理员 |
| `status` | `TINYINT` | 否 | 默认 `1` | `1` 正常、`0` 禁用 |
| `create_time` | `DATETIME` | 否 | 默认 `CURRENT_TIMESTAMP` | 注册时间 |
| `update_time` | `DATETIME` | 否 | 默认当前时间，更新时自动刷新 | 账号资料最后更新时间 |

### 2.2 `task_category` 任务分类

| 字段 | MySQL 类型 | 可空 | 键、默认值或约束 | 含义 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | 否 | PK，自增 | 分类 ID |
| `user_id` | `BIGINT` | 否 | FK → `sys_user.id`，`CASCADE` | 分类所属用户 |
| `name` | `VARCHAR(50)` | 否 | — | 分类名称 |
| `color` | `VARCHAR(20)` | 是 | — | 分类展示颜色 |
| `sort_order` | `INT` | 否 | 默认 `0` | 分类排序值，数值越小越靠前 |
| `create_time` | `DATETIME` | 否 | 默认 `CURRENT_TIMESTAMP` | 分类创建时间 |
| `update_time` | `DATETIME` | 否 | 默认当前时间，更新时自动刷新 | 分类最后更新时间 |

复合唯一键 `(user_id, name)` 保证同一用户的分类名称唯一。删除分类后，其下任务的 `category_id` 置空。

### 2.3 `task` 任务

| 字段 | MySQL 类型 | 可空 | 键、默认值或约束 | 含义 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | 否 | PK，自增 | 任务 ID |
| `user_id` | `BIGINT` | 否 | FK → `sys_user.id`，`CASCADE` | 任务所属用户 |
| `category_id` | `BIGINT` | 是 | FK → `task_category.id`，`SET NULL` | 可选任务分类 |
| `title` | `VARCHAR(200)` | 否 | — | 任务名称 |
| `description` | `TEXT` | 是 | — | 任务描述 |
| `attention_notes` | `TEXT` | 是 | — | 注意事项 |
| `priority` | `VARCHAR(20)` | 否 | 默认 `MEDIUM` | `URGENT` 紧急、`HIGH` 高、`MEDIUM` 中、`LOW` 低 |
| `status` | `VARCHAR(20)` | 否 | 默认 `TODO` | `TODO` 待处理、`IN_PROGRESS` 进行中、`DONE` 已完成 |
| `plan_date` | `DATE` | 是 | — | 日程归属日期，空值表示未安排 |
| `deadline` | `DATE` | 是 | 与 `plan_date` 同时存在时须满足 `deadline >= plan_date` | 任务截止日期 |
| `reminder_date` | `DATE` | 是 | — | 用户设置的自定义提醒日期 |
| `complete_time` | `DATETIME` | 是 | — | 进入 `DONE` 时写入，回退到未完成时清空 |
| `create_time` | `DATETIME` | 否 | 默认 `CURRENT_TIMESTAMP` | 任务创建时间 |
| `update_time` | `DATETIME` | 否 | 默认当前时间，更新时自动刷新 | 任务最后更新时间 |

删除任务时级联删除提醒与状态日志，关联通知和事项复盘保留，两个表中的 `task_id` 置空。后端另校验分类归属和自定义提醒日期规则。[数据库设计草案 §4.4](TaskFlow-数据库设计草案.md) · [接口清单 §4.1](TaskFlow-接口契约文档.md)

### 2.4 `sys_notification` 站内通知

| 字段 | MySQL 类型 | 可空 | 键、默认值或约束 | 含义 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | 否 | PK，自增 | 通知 ID |
| `user_id` | `BIGINT` | 否 | FK → `sys_user.id`，`CASCADE` | 接收通知的用户 |
| `task_id` | `BIGINT` | 是 | FK → `task.id`，`SET NULL` | 通知可跳转的关联任务 |
| `type` | `VARCHAR(30)` | 否 | 枚举值检查 | `TODAY_TASK` 今日任务、`DUE_SOON` 即将到期、`OVERDUE` 逾期、`TASK_REMINDER` 自定义提醒、`TASK_DONE` 完成通知 |
| `title` | `VARCHAR(200)` | 否 | — | 通知标题 |
| `content` | `VARCHAR(500)` | 否 | — | 通知正文 |
| `is_read` | `TINYINT` | 否 | 默认 `0` | `0` 未读、`1` 已读 |
| `read_time` | `DATETIME` | 是 | — | 首次标记已读的时间 |
| `create_time` | `DATETIME` | 否 | 默认 `CURRENT_TIMESTAMP` | 通知生成时间 |

### 2.5 `task_reminder` 任务提醒记录

| 字段 | MySQL 类型 | 可空 | 键、默认值或约束 | 含义 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | 否 | PK，自增 | 提醒记录 ID |
| `task_id` | `BIGINT` | 否 | FK → `task.id`，`CASCADE` | 提醒对应的任务 |
| `user_id` | `BIGINT` | 否 | FK → `sys_user.id`，`CASCADE` | 提醒所属用户，用于按用户查询 |
| `reminder_type` | `VARCHAR(30)` | 否 | 枚举值检查 | `TODAY` 今日任务、`DUE_SOON` 即将到期、`OVERDUE` 逾期、`CUSTOM` 自定义 |
| `target_date` | `DATE` | 否 | — | 提醒对应的计划日、截止日或自定义提醒日，用于去重 |
| `remind_date` | `DATE` | 否 | — | 应触发提醒的日期，即将到期和逾期分别为截止日前一天、后一天 |
| `status` | `VARCHAR(20)` | 否 | 默认 `PENDING` | `PENDING` 待触发、`SENT` 已触发、`CANCELLED` 已失效 |
| `notification_id` | `BIGINT` | 是 | FK → `sys_notification.id`，`SET NULL` | 触发时生成的站内通知 ID |
| `create_time` | `DATETIME` | 否 | 默认 `CURRENT_TIMESTAMP` | 提醒记录创建时间 |
| `update_time` | `DATETIME` | 否 | 默认当前时间，更新时自动刷新 | 提醒记录最后更新时间 |

复合唯一键 `(task_id, reminder_type, target_date)` 保证同一任务、同一类型和目标日期只对应一条提醒记录。索引 `(status, remind_date)` 支持查询待触发提醒。[数据库设计草案 §4.1](TaskFlow-数据库设计草案.md)

### 2.6 `task_status_log` 任务状态变更日志

| 字段 | MySQL 类型 | 可空 | 键、默认值或约束 | 含义 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | 否 | PK，自增 | 状态日志 ID |
| `task_id` | `BIGINT` | 否 | FK → `task.id`，`CASCADE` | 发生状态变更的任务 |
| `user_id` | `BIGINT` | 否 | FK → `sys_user.id`，`CASCADE` | 日志所属用户 |
| `from_status` | `VARCHAR(20)` | 是 | 非空时检查任务状态枚举 | 变更前状态，任务创建时为空 |
| `to_status` | `VARCHAR(20)` | 否 | 检查任务状态枚举 | 变更后状态，任务创建时为 `TODO` |
| `create_time` | `DATETIME` | 否 | 默认 `CURRENT_TIMESTAMP` | 状态变更时间 |

### 2.7 `review` 复盘记录

| 字段 | MySQL 类型 | 可空 | 键、默认值或约束 | 含义 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | 否 | PK，自增 | 复盘 ID |
| `user_id` | `BIGINT` | 否 | FK → `sys_user.id`，`CASCADE` | 复盘所属用户 |
| `review_type` | `VARCHAR(20)` | 否 | 枚举值检查 | `DAILY` 每日复盘、`TASK` 事项复盘 |
| `task_id` | `BIGINT` | 是 | FK → `task.id`，`SET NULL` | 事项复盘可选关联的个人任务，每日复盘须为空 |
| `title` | `VARCHAR(200)` | 是 | 事项复盘由后端校验必填 | 复盘标题 |
| `review_date` | `DATE` | 否 | — | 复盘日期 |
| `daily_key` | `DATE` | 是 | `STORED` 生成列 | 每日复盘取 `review_date`，事项复盘取 `NULL` |
| `background` | `TEXT` | 是 | — | 事项复盘的事件背景 |
| `target_result` | `TEXT` | 是 | — | 事项复盘的目标结果 |
| `actual_result` | `TEXT` | 是 | — | 事项复盘的实际结果，或每日复盘的未完成事项 |
| `achievements` | `TEXT` | 是 | — | 事项复盘中做得好的地方，或每日复盘的今日完成 |
| `problems` | `TEXT` | 是 | — | 遇到的问题 |
| `lessons` | `TEXT` | 是 | — | 经验总结或今日收获 |
| `improvement_plan` | `TEXT` | 是 | — | 改进计划或改进方向 |
| `create_time` | `DATETIME` | 否 | 默认 `CURRENT_TIMESTAMP` | 复盘创建时间 |
| `update_time` | `DATETIME` | 否 | 默认当前时间，更新时自动刷新 | 复盘最后更新时间 |

复合唯一键 `(user_id, daily_key)` 保证同一用户每天最多一条每日复盘。事项复盘的 `daily_key` 为 `NULL`，可在同一天存在多条。后端校验每日复盘的 `task_id` 为空，关联任务时校验归属。[数据库设计草案 §4.3](TaskFlow-数据库设计草案.md) · [接口清单 §8.1](TaskFlow-接口契约文档.md)

### 2.8 `user_setting` 用户个人设置

| 字段 | MySQL 类型 | 可空 | 键、默认值或约束 | 含义 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT` | 否 | PK，自增 | 设置记录 ID |
| `user_id` | `BIGINT` | 否 | FK → `sys_user.id`，`CASCADE`，UK | 设置所属用户，每个用户最多一条 |
| `reminder_enabled` | `TINYINT` | 否 | 默认 `1` | 提醒总开关，`1` 开启、`0` 关闭 |
| `today_reminder_enabled` | `TINYINT` | 否 | 默认 `1` | 今日任务提醒开关，`1` 开启、`0` 关闭 |
| `due_soon_reminder_enabled` | `TINYINT` | 否 | 默认 `1` | 即将到期提醒开关，`1` 开启、`0` 关闭 |
| `overdue_reminder_enabled` | `TINYINT` | 否 | 默认 `1` | 逾期提醒开关，`1` 开启、`0` 关闭 |
| `default_task_view` | `VARCHAR(20)` | 否 | 默认 `LIST` | `LIST` 列表、`BOARD` 看板 |
| `create_time` | `DATETIME` | 否 | 默认 `CURRENT_TIMESTAMP` | 设置初始化时间 |
| `update_time` | `DATETIME` | 否 | 默认当前时间，更新时自动刷新 | 设置最后更新时间 |
