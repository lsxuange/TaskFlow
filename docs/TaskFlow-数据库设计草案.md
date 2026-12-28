# TaskFlow 数据库设计草案

> 版本：草案 v0.4.1（2026-12-15，已与交互设计及接口清单对齐）
> 修订说明（v0.4.1）：批次 0 在 MySQL 9.3（InnoDB）干净库验证建表脚本时发现，MySQL 不允许 CHECK 约束引用带 `ON DELETE SET NULL` 外键动作的列（ERROR 3823），原 `ck_review_daily_task` 无法创建。现移除该 CHECK，“DAILY 复盘不关联任务”由 Service 校验（DAILY 传入 taskId 返回 400），`sql/schema.sql` 已按此定稿；其余 DDL、索引、生成列与唯一约束验证通过。
> 依据：《TaskFlow-需求规格说明书.md》《TaskFlow-需求分析决议记录.md》《TaskFlow-移动端页面与交互设计说明.md》
> 数据库：MySQL 8.0.16+（CHECK 约束需 8.0.16 及以上），InnoDB，utf8mb4
> 说明：8 张表覆盖需求基线要求；DDL 已定稿为 `sql/schema.sql`（批次 0 在 MySQL 9.3 干净库验证通过）。
> 修订说明：v0.2 根据评审意见明确提醒状态机与扫描口径，补充查询索引、外键与约束；v0.3 确认第 7 节全部事项按默认方案执行；v0.4 同步补充决议 #22~#31（提醒日期校验、文本上限、摘要字段、T6 保留、禁用账号 Token 401、完成通知与提醒边界等），接口联动事项同步至接口清单 v0.3。

## 1. 表清单

| 序号 | 表名 | 用途 | 与基线的差异说明 |
| --- | --- | --- | --- |
| 1 | sys_user | 用户账号、角色、状态 | 无 |
| 2 | task_category | 用户自定义任务分类 | 增加 color、sort_order 便于展示 |
| 3 | task | 任务主体 | 明确 `reminder_date`，增加 `complete_time`（决议 #4、#7） |
| 4 | sys_notification | 站内通知 | 无 |
| 5 | task_reminder | 提醒触发记录，防重复生成 | 按决议 #4 细化为“待触发/已触发/已失效”记录；调整到通知表之后，便于 `notification_id` 建立外键 |
| 6 | task_status_log | 任务状态变更历史 | 无 |
| 7 | review | 每日复盘与事项复盘统一实体 | 增加生成列 `daily_key` 及唯一索引（决议 #11） |
| 8 | user_setting | 用户个人设置 | 按决议 #16 明确设置项 |

## 2. ER 关系

```mermaid
erDiagram
    sys_user ||--o{ task : "拥有"
    sys_user ||--o{ task_category : "拥有"
    sys_user ||--o{ review : "创建"
    sys_user ||--o{ sys_notification : "接收"
    sys_user ||--|| user_setting : "配置"
    sys_user ||--o{ task_reminder : "拥有"
    sys_user ||--o{ task_status_log : "产生"
    task_category ||--o{ task : "分类"
    task ||--o{ task_reminder : "提醒记录"
    task ||--o{ task_status_log : "状态日志"
    sys_notification |o--o| task_reminder : "提醒记录对应的通知"
    task ||--o{ sys_notification : "关联"
    task ||--o{ review : "关联事项复盘"
```

## 3. 建表 DDL

```sql
CREATE DATABASE IF NOT EXISTS taskflow
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
USE taskflow;

-- 1. 用户
CREATE TABLE sys_user (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  username    VARCHAR(50)  NOT NULL COMMENT '登录账号',
  password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密密码',
  nickname    VARCHAR(50)  NOT NULL DEFAULT '' COMMENT '昵称',
  avatar      VARCHAR(255) NULL COMMENT '头像地址',
  role        VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT '角色：USER/ADMIN',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '账号状态：1正常 0禁用',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username),
  CONSTRAINT ck_user_role   CHECK (role IN ('USER', 'ADMIN')),
  CONSTRAINT ck_user_status CHECK (status IN (0, 1))
) ENGINE=InnoDB COMMENT='用户账号';

-- 2. 任务分类
CREATE TABLE task_category (
  id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  user_id     BIGINT      NOT NULL COMMENT '所属用户',
  name        VARCHAR(50) NOT NULL COMMENT '分类名称',
  color       VARCHAR(20) NULL COMMENT '展示颜色，如 #4F7CFF',
  sort_order  INT         NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_category_user_name (user_id, name),
  CONSTRAINT fk_category_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='任务分类';

-- 3. 任务
CREATE TABLE task (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '任务ID',
  user_id         BIGINT       NOT NULL COMMENT '所属用户',
  category_id     BIGINT       NULL COMMENT '任务分类',
  title           VARCHAR(200) NOT NULL COMMENT '任务名称',
  description     TEXT         NULL COMMENT '任务描述',
  attention_notes TEXT         NULL COMMENT '注意事项',
  priority        VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM' COMMENT '优先级：URGENT/HIGH/MEDIUM/LOW',
  status          VARCHAR(20)  NOT NULL DEFAULT 'TODO' COMMENT '状态：TODO/IN_PROGRESS/DONE',
  plan_date       DATE         NULL COMMENT '计划日期',
  deadline        DATE         NULL COMMENT '截止日期',
  reminder_date   DATE         NULL COMMENT '提醒日期',
  complete_time   DATETIME     NULL COMMENT '完成时间：变为 DONE 时写入，回退时清空',
  create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_task_user_status (user_id, status),
  KEY idx_task_user_plan (user_id, plan_date),
  KEY idx_task_user_deadline (user_id, deadline),
  KEY idx_task_user_complete (user_id, complete_time),
  KEY idx_task_user_create (user_id, create_time),
  KEY idx_task_category (category_id),
  CONSTRAINT fk_task_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_task_category FOREIGN KEY (category_id) REFERENCES task_category (id) ON DELETE SET NULL,
  CONSTRAINT ck_task_priority CHECK (priority IN ('URGENT', 'HIGH', 'MEDIUM', 'LOW')),
  CONSTRAINT ck_task_status   CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE')),
  CONSTRAINT ck_task_dates    CHECK (plan_date IS NULL OR deadline IS NULL OR deadline >= plan_date)
) ENGINE=InnoDB COMMENT='任务';

-- 4. 站内通知
CREATE TABLE sys_notification (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '通知ID',
  user_id     BIGINT       NOT NULL COMMENT '接收用户',
  task_id     BIGINT       NULL COMMENT '关联任务，用于点击跳转；任务删除后置空',
  type        VARCHAR(30)  NOT NULL COMMENT 'TODAY_TASK/DUE_SOON/OVERDUE/TASK_REMINDER/TASK_DONE',
  title       VARCHAR(200) NOT NULL COMMENT '通知标题',
  content     VARCHAR(500) NOT NULL COMMENT '通知内容',
  is_read     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
  read_time   DATETIME     NULL COMMENT '已读时间',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_notification_user_read (user_id, is_read, create_time),
  KEY idx_notification_user_time (user_id, create_time),
  KEY idx_notification_task (task_id),
  CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_notification_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE SET NULL,
  CONSTRAINT ck_notification_type CHECK (type IN ('TODAY_TASK', 'DUE_SOON', 'OVERDUE', 'TASK_REMINDER', 'TASK_DONE')),
  CONSTRAINT ck_notification_read CHECK (is_read IN (0, 1))
) ENGINE=InnoDB COMMENT='站内通知';

-- 5. 任务提醒记录
CREATE TABLE task_reminder (
  id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '提醒记录ID',
  task_id         BIGINT      NOT NULL COMMENT '关联任务',
  user_id         BIGINT      NOT NULL COMMENT '所属用户（冗余，便于按用户查询）',
  reminder_type   VARCHAR(30) NOT NULL COMMENT '类型：TODAY/DUE_SOON/OVERDUE/CUSTOM',
  target_date     DATE        NOT NULL COMMENT '目标日期：TODAY=plan_date；DUE_SOON/OVERDUE=deadline；CUSTOM=reminder_date',
  remind_date     DATE        NOT NULL COMMENT '应触发日期：TODAY=plan_date；DUE_SOON=deadline-1天；OVERDUE=deadline+1天；CUSTOM=reminder_date',
  status          VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/SENT/CANCELLED',
  notification_id BIGINT      NULL COMMENT '生成的通知ID',
  create_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_reminder_dedup (task_id, reminder_type, target_date),
  KEY idx_reminder_scan (status, remind_date),
  KEY idx_reminder_user (user_id),
  KEY idx_reminder_notification (notification_id),
  CONSTRAINT fk_reminder_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE CASCADE,
  CONSTRAINT fk_reminder_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_reminder_notification FOREIGN KEY (notification_id) REFERENCES sys_notification (id) ON DELETE SET NULL,
  CONSTRAINT ck_reminder_type   CHECK (reminder_type IN ('TODAY', 'DUE_SOON', 'OVERDUE', 'CUSTOM')),
  CONSTRAINT ck_reminder_status CHECK (status IN ('PENDING', 'SENT', 'CANCELLED'))
) ENGINE=InnoDB COMMENT='任务提醒记录';

-- 6. 任务状态变更历史
CREATE TABLE task_status_log (
  id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  task_id     BIGINT      NOT NULL COMMENT '关联任务',
  user_id     BIGINT      NOT NULL COMMENT '所属用户',
  from_status VARCHAR(20) NULL COMMENT '变更前状态；创建任务时为 NULL',
  to_status   VARCHAR(20) NOT NULL COMMENT '变更后状态',
  create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变更时间',
  PRIMARY KEY (id),
  KEY idx_status_log_task (task_id, create_time),
  KEY idx_status_log_user (user_id),
  CONSTRAINT fk_status_log_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE CASCADE,
  CONSTRAINT fk_status_log_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT ck_status_log_from CHECK (from_status IS NULL OR from_status IN ('TODO', 'IN_PROGRESS', 'DONE')),
  CONSTRAINT ck_status_log_to   CHECK (to_status IN ('TODO', 'IN_PROGRESS', 'DONE'))
) ENGINE=InnoDB COMMENT='任务状态变更历史';

-- 7. 复盘记录（每日复盘 + 事项复盘）
CREATE TABLE review (
  id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '复盘ID',
  user_id          BIGINT       NOT NULL COMMENT '所属用户',
  review_type      VARCHAR(20)  NOT NULL COMMENT '类型：DAILY 每日复盘 / TASK 事项复盘',
  task_id          BIGINT       NULL COMMENT '关联任务（仅事项复盘可选），任务删除后置空',
  title            VARCHAR(200) NULL COMMENT '复盘标题；每日复盘可为空',
  review_date      DATE         NOT NULL COMMENT '复盘日期',
  daily_key        DATE GENERATED ALWAYS AS (
                     CASE WHEN review_type = 'DAILY' THEN review_date ELSE NULL END
                   ) STORED COMMENT '每日复盘唯一键辅助列；事项复盘为 NULL',
  background       TEXT         NULL COMMENT '事件背景（事项复盘）',
  target_result    TEXT         NULL COMMENT '目标结果（事项复盘）',
  actual_result    TEXT         NULL COMMENT '实际结果（事项复盘）/ 未完成事项（每日复盘）',
  achievements     TEXT         NULL COMMENT '做得好的地方（事项复盘）/ 今日完成（每日复盘）',
  problems         TEXT         NULL COMMENT '存在的问题（事项复盘）/ 遇到的问题（每日复盘）',
  lessons          TEXT         NULL COMMENT '经验总结（事项复盘）/ 今日收获（每日复盘）',
  improvement_plan TEXT         NULL COMMENT '改进计划（事项复盘）/ 改进方向（每日复盘）',
  create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_review_user_daily (user_id, daily_key),
  KEY idx_review_user_type_date (user_id, review_type, review_date),
  KEY idx_review_task (task_id),
  CONSTRAINT fk_review_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_review_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE SET NULL,
  CONSTRAINT ck_review_type CHECK (review_type IN ('DAILY', 'TASK'))
  -- 说明：MySQL 不允许 CHECK 约束引用带 ON DELETE SET NULL 外键动作的列（ERROR 3823），
  --       原 ck_review_daily_task 无法创建；“DAILY 复盘 task_id 必须为 NULL”由 Service 校验并在传入 taskId 时返回 400。
) ENGINE=InnoDB COMMENT='复盘记录';

-- 8. 用户个人设置
CREATE TABLE user_setting (
  id                       BIGINT   NOT NULL AUTO_INCREMENT COMMENT '设置ID',
  user_id                  BIGINT   NOT NULL COMMENT '所属用户',
  reminder_enabled         TINYINT  NOT NULL DEFAULT 1 COMMENT '提醒总开关：1开 0关',
  today_reminder_enabled   TINYINT  NOT NULL DEFAULT 1 COMMENT '今日任务提醒开关',
  due_soon_reminder_enabled TINYINT NOT NULL DEFAULT 1 COMMENT '即将到期提醒开关',
  overdue_reminder_enabled TINYINT  NOT NULL DEFAULT 1 COMMENT '逾期提醒开关',
  default_task_view        VARCHAR(20) NOT NULL DEFAULT 'LIST' COMMENT '默认任务视图：LIST/BOARD',
  create_time              DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time              DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_setting_user (user_id),
  CONSTRAINT fk_setting_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE,
  CONSTRAINT ck_setting_view CHECK (default_task_view IN ('LIST', 'BOARD')),
  CONSTRAINT ck_setting_today   CHECK (today_reminder_enabled IN (0, 1)),
  CONSTRAINT ck_setting_due     CHECK (due_soon_reminder_enabled IN (0, 1)),
  CONSTRAINT ck_setting_overdue CHECK (overdue_reminder_enabled IN (0, 1)),
  CONSTRAINT ck_setting_remind  CHECK (reminder_enabled IN (0, 1))
) ENGINE=InnoDB COMMENT='用户个人设置';
```

## 4. 关键业务规则落库说明

### 4.1 提醒生成流程（决议 #4、#5）

#### 4.1.1 提醒类型、生成条件与触发口径

| reminder_type | 生成条件（任务未完成） | target_date | remind_date | 触发口径 | 通知 type | 受控开关 |
| --- | --- | --- | --- | --- | --- | --- |
| TODAY | `plan_date` 非空且 `plan_date >= 今日` | `plan_date` | `plan_date` | 仅 `remind_date = 今日` 时触发，不补发过去日期 | TODAY_TASK | today_reminder_enabled |
| DUE_SOON | `deadline` 非空且 `deadline - 1 >= 今日`（即 `deadline >= 明日`） | `deadline` | `deadline - 1 天` | 仅 `remind_date = 今日` 时触发，不补发 | DUE_SOON | due_soon_reminder_enabled |
| OVERDUE | `deadline` 非空（过期任务保存后按下方规则补发一次） | `deadline` | `deadline + 1 天` | `remind_date <= 今日` 时触发一次 | OVERDUE | overdue_reminder_enabled |
| CUSTOM | `reminder_date` 非空且 `reminder_date >= 今日` | `reminder_date` | `reminder_date` | 仅 `remind_date = 今日` 时触发，不补发过去日期 | TASK_REMINDER | 仅受 reminder_enabled 总开关控制 |

- 提醒触发前需同时满足 `reminder_enabled = 1` 与对应子开关为 1；`TASK_DONE` 通知不受提醒开关影响（决议 #5、#14）。
- 同一任务同一天命中多种提醒（如 TODAY + CUSTOM，或 OVERDUE + CUSTOM）时，默认按不同类型各生成一条通知；如需合并见第 7 节已确认事项。
- 因此创建任务时传入过去的 `plan_date` / `reminder_date` 不会生成“今日任务 / 自定义提醒”记录；已过期任务只由 OVERDUE 补发一次。接口层建议校验 `reminderDate` 不早于今日（编辑已有任务保留历史值除外）。

#### 4.1.2 同步规则（任务创建/编辑/改期/改状态时）

在 Service 事务内按任务当前字段计算“期望提醒集合”，再与 `task_reminder` 现有记录按唯一键 `(task_id, reminder_type, target_date)` 对齐。同步过程不物理删除提醒记录（只有删除任务时随外键级联删除）：

- 期望集合中已有 `PENDING` 记录：保留，不删除重插。
- 现有 `PENDING` 记录不在期望集合中（日期被修改、任务已完成、状态不再满足生成条件等）：置为 `CANCELLED`。
- 现有 `SENT` 记录：保持 `SENT`，不重建、不重发；即使日期改走再改回，同一唯一键也不会再次提醒。
- 现有 `CANCELLED` 记录重新进入期望集合时：
  - `OVERDUE`：任务恢复未完成即可改回 `PENDING`。
  - `TODAY / DUE_SOON / CUSTOM`：仅当 `remind_date >= 今日` 时改回 `PENDING`；`remind_date < 今日` 的保持 `CANCELLED`，避免补发过期语义的提醒。
- 期望集合中不存在的唯一键：插入 `PENDING` 记录。
- 任务变为 `DONE`：该任务全部 `PENDING` 记录置为 `CANCELLED`；状态回退为未完成时再按上述规则同步恢复。
- 状态从 `DONE` 回退后再次完成：回退产生新的完成事件，重新写入 `complete_time` 并生成一条新的 `TASK_DONE` 通知。重复提交当前 `DONE` 状态仍按幂等处理，不改写时间或重复通知。
- 状态从 `DONE` 回退后，若 `OVERDUE` 记录曾因完成任务被取消且 `remind_date <= 今日`，允许恢复为 `PENDING`，事务提交后立即补发一次。已处于 `SENT` 的 `OVERDUE` 记录保持 `SENT`，不重复发送；过去日期的 `TODAY / DUE_SOON / CUSTOM` 不补发。
- 如使用 `INSERT ... ON DUPLICATE KEY UPDATE`，只允许在 `CANCELLED → PENDING` 场景更新状态，禁止将 `SENT` 改回 `PENDING`。

#### 4.1.3 定时扫描与即时触发

- 每日 08:00 执行 Spring Scheduling 扫描，候选条件如下：
  - `status = 'PENDING'` 且 `reminder_type IN ('TODAY', 'DUE_SOON', 'CUSTOM')` 且 `remind_date = CURDATE()`。
  - `status = 'PENDING'` 且 `reminder_type = 'OVERDUE'` 且 `remind_date <= CURDATE()`。
- 扫描时校验：任务存在、任务未完成、用户对应提醒开关开启。若任务已完成或开关关闭：不生成通知，提醒记录置为 `CANCELLED`，避免开关稍后打开时补发过期提醒（默认策略，见第 7 节已确认事项）；任务不存在时记录已随外键级联删除。
- 扫描遇到 `sys_user.status = 0` 时直接跳过该用户，不生成通知，也不修改其 `PENDING` 提醒；账号重新启用后按当前日期规则恢复扫描。
- 生成通知时必须原子占用提醒记录，防止多实例或重叠调度重复通知：在同一事务内执行 `UPDATE task_reminder SET status = 'SENT', notification_id = ? WHERE id = ? AND status = 'PENDING'`，受影响行数为 1 才插入 `sys_notification` 并提交；列表较大时可配合 `SELECT ... FOR UPDATE SKIP LOCKED` 分片处理。
- 任务创建/编辑/改期/改状态保存事务提交后，立即对同步后满足上述候选条件的 `PENDING` 记录执行一次同样的“原子占用 + 通知生成”流程，避免 08:00 之后新建的当日任务漏提醒；已处于 `SENT` 的记录不会重复处理。
- 通知类型映射：`TODAY → TODAY_TASK`、`DUE_SOON → DUE_SOON`、`OVERDUE → OVERDUE`、`CUSTOM → TASK_REMINDER`；任务变为 `DONE` 时的 `TASK_DONE` 通知由状态变更接口立即写入，不依赖提醒记录扫描。

#### 4.1.4 失效处理

- 任务变为 `DONE`：所有未触发的 `PENDING` 记录置为 `CANCELLED`。
- 任务删除：`task_reminder` 随外键级联删除；若已完成触发，对应通知保留（`task_id` 置空）。
- 任务保持未完成但日期被修改：不再命中的旧 `PENDING` 记录置为 `CANCELLED`，新日期按 4.1.2 生成或恢复 `PENDING`。
- 用户账号被禁用时，扫描跳过该用户，不生成通知，也不修改其 `PENDING` 提醒状态。账号重新启用后恢复扫描，`TODAY / DUE_SOON / CUSTOM` 不补发过去日期，`OVERDUE` 按 `remind_date <= 今日` 最多补发一次。

### 4.2 状态与完成时间（决议 #7、#8）

- 创建任务时写入一条 `task_status_log`：`from_status = NULL, to_status = 'TODO'`。
- 每次状态变化写入日志；目标状态与当前状态相同时按幂等处理：不写日志、不重复发完成通知、不改写 `complete_time`。
- 目标状态为 `DONE` 时写入 `complete_time = NOW()`，并立即生成 `TASK_DONE` 通知；目标状态非 `DONE` 时清空 `complete_time`。
- 任意两状态之间允许切换（含 `DONE → TODO`）。
- 状态日志查询建议按 `create_time DESC, id DESC` 排序，避免同一秒内多次变更排序不稳定。

### 4.3 每日复盘唯一性（决议 #10、#11）

- `daily_key` 生成列在每日复盘时等于 `review_date`，事项复盘时为 `NULL`。
- `uk_review_user_daily (user_id, daily_key)` 利用 MySQL 唯一索引允许多个 NULL 的特性，保证“每人每天最多一条每日复盘”，且不影响事项复盘。
- `DAILY` 复盘不关联任务（`task_id` 必须为 NULL）由 Service 校验（传入非空返回 400）：MySQL 不允许 CHECK 约束引用带 `ON DELETE SET NULL` 外键动作的列（ERROR 3823），故不在库层建 CHECK；跨用户的 `task_id` 归属同样由 Service 校验。
- 事项复盘 `TASK` 的标题必填等类型字段规则由 Service 校验；编辑每日复盘修改 `review_date` 命中已有记录时应返回 409，并捕获唯一键冲突做兜底。
- 复盘关联任务时，应校验任务属于当前用户且状态/类型符合接口约定（决议 #12）。

### 4.4 删除任务的数据处理（决议 #9、#12）

| 关联数据 | 处理方式 |
| --- | --- |
| task_reminder | 外键 `ON DELETE CASCADE` 级联删除 |
| task_status_log | 外键 `ON DELETE CASCADE` 级联删除 |
| sys_notification | 外键 `ON DELETE SET NULL`，通知保留但失去跳转目标 |
| review | 外键 `ON DELETE SET NULL`，关联的事项复盘保留，变为独立复盘 |

### 4.5 今日任务统计口径（决议 #6）

- 今日任务集合 = `plan_date = 今日` 或 `deadline = 今日`（按任务去重）。
- 今日待办数 = 今日任务集合中 `status != 'DONE'` 的数量。
- 今日已完成数 = `complete_time` 落在今日的全部任务数量。
- 今日完成率 = 今日已完成数 ÷（今日任务集合 ∪ 今日已完成任务的并集数量），百分比保留一位小数；分母为 0 时为 0。
- 实现约束：`complete_time` 的今日条件必须写成范围查询 `complete_time >= 今日 00:00:00 AND complete_time < 明日 00:00:00`，不要使用 `DATE(complete_time) = 今日`，以命中 `idx_task_user_complete`；同理 `createdToday` 使用 `create_time` 范围查询命中 `idx_task_user_create`。

### 4.6 时间、时区与查询约定

- 所有 `DATETIME` 字段按本地时间存储，统一时区为 `Asia/Shanghai`：MySQL `time_zone`、JDBC `serverTimezone`、JVM `-Duser.timezone`、Jackson 序列化时区保持一致，确保 `CURDATE()`/`NOW()` 与 Java `LocalDate.now()` 判断的“今日”一致。
- 日期过滤统一使用左闭右开区间 `[startDate, endDate + 1 天)`，避免对日期列套函数导致索引失效。
- 分页列表的稳定排序：时间倒序后追加 `id DESC` 作为次级排序（通知、状态日志、复盘列表等）。
- 提醒扫描、任务保存即时触发、状态变更写入 `complete_time` 均使用同一时间源语义，不要在部分逻辑中使用 Java 时间、另一部分使用数据库时间做日期边界判断。

## 5. 初始化数据说明（data.sql 草案）

- 初始化管理员账号：`username = admin`，`role = ADMIN`，密码为开发时生成的 BCrypt 哈希并写入 `data.sql`。
- 普通用户注册时由 Service 在同一事务内：插入 `sys_user`、插入 `user_setting` 默认记录、插入“学习 / 工作 / 生活”三个 `task_category`。
- 可按需初始化一个演示普通用户及其任务、复盘、通知示例数据，便于 P4 联调与截图。

## 6. 与接口文档的联动事项（已同步至接口清单 v0.3）

以下接口行为已在接口清单 v0.3 同步落实，避免出现“库约束报 500”或口径不一致：

| 编号 | 联动事项 | 处理规则 |
| --- | --- | --- |
| L1 | T5/T8 修改任务日期 | Service 校验 `deadline >= plan_date`、`reminderDate` 新建/修改不早于今日（未修改保留原值），且同时存在 `deadline` 时 `reminderDate <= deadline`（含 PATCH 合并后），不满足返回 400；T8 将 `planDate` 改到 `deadline` 之后同样拦截，不能依赖数据库 `ck_task_dates` 抛异常 |
| L2 | T7 状态变更幂等 | 目标状态与当前状态相同时直接返回成功，不写状态日志、不重复生成 `TASK_DONE` 通知、不改写 `complete_time`；`DONE → 未完成 → DONE` 视为新的完成事件，重新写入完成时间并生成一条完成通知 |
| L3 | R2/R4 每日复盘唯一性 | R2 重复创建、R4 修改日期撞到已有每日复盘均返回 409；R6 查不到复盘返回 HTTP 200 + `data: null`，不返回 404 |
| L4 | 账号禁用与 JWT | 决议 #3 不做服务端 Token 黑名单，但 AD3 禁用账号后需立即阻断旧 Token：JWT 鉴权过滤器校验 `sys_user.status = 1`，被禁用用户已有 Token 返回 401（前端清 Token 回登录页）；登录时禁用账号仍返回 403；修改密码后旧 Token 按决议 #3 处理并在接口文档注明 |
| L5 | 通知关联任务被删除 | 任务删除后通知 `task_id` 为 NULL，点击该类通知时只标记已读并提示“任务已删除”，不跳转任务详情 |
| L6 | 校验规则与字段长度 | 接口校验与库表长度对齐：`nickname`、分类 `name` 最长 50，`avatar` 最长 255，`title` 最长 200，任务描述/注意事项及复盘多行文本接口上限 2000 字符；重复用户名/分类名统一返回 409；编辑资料昵称非空 1~50，头像仅静态预设路径（无上传接口） |
| L7 | 统一错误语义 | 错误响应体与成功响应体格式一致且 `code` 与 HTTP 状态码一致；资源不存在返回 404，资源存在但不属于当前用户返回 403 |
| L8 | DONE 回退后的逾期提醒 | 回退后允许对被取消且 `remind_date <= 今日` 的 `OVERDUE` 记录即时恢复并补发；已 `SENT` 的记录不重发，其他过去日期提醒不补发 |
| L9 | 禁用账号与提醒扫描 | 扫描跳过禁用账号，保持其 `PENDING` 提醒；重新启用后按当前日期规则恢复扫描 |

## 7. 已确认事项（原待确认事项）

以下事项已于 2026-12-15 确认，**全部按默认方案执行**，作为 `schema.sql` 与接口清单定稿依据：

| 编号 | 确认事项 | 确认结论 | 未采用备选 | 影响范围 |
| --- | --- | --- | --- | --- |
| Q1 | 提醒补发策略 | `TODAY / DUE_SOON / CUSTOM` 仅在当天触发，不补发；`OVERDUE` 允许 `remind_date <= 今日` 一次性补发 | 四类提醒均允许跨天补发 | 数据库 4.1；接口扫描说明 |
| Q2 | 用户关闭提醒开关时，待触发记录如何处理 | 扫描/保存时发现开关关闭，将记录置为 `CANCELLED`，之后打开开关不补发 | 保留 `PENDING`，开关重新打开后当天仍可触发 | 数据库 4.1.3；接口 P2 |
| Q3 | 同一任务同一天命中多种提醒（如 TODAY + CUSTOM） | 按提醒类型分别生成多条通知 | 按任务合并为一条通知 | 数据库 4.1.1；通知展示 |
| Q4 | `task.reminder_date` 是否允许设为过去日期及与截止日期的关系 | 新建或修改后的 `reminderDate` 早于今日时接口返回 400（编辑任务未改该字段时保留原值）；与 `deadline` 同时存在时必须满足 `reminderDate <= deadline`（含 PATCH 合并后） | 允许保存但同步时跳过 | 接口 T3/T5；数据库 4.1.1 |
| Q5 | `task_category.sort_order` 去留 | 保留字段，接口 C1/C2/C3 支持 `sortOrder` 的读取与设置，按 `sortOrder`、`id` 升序排序 | 删除字段，分类仅按 `id` 升序排列 | DDL；接口 C1~C3 |
| Q6 | 基线“优先级、状态必填”与草案默认值的差异 | 接受草案默认：`priority` 默认 `MEDIUM`、创建固定 `TODO`，状态通过 T7 切换 | 创建接口要求显式传入 `priority`、`status` | 接口 T3、4.1 |
| Q7 | 任务/复盘等编辑接口的更新语义 | 统一采用局部更新语义：未传字段保持原值，显式 `null` 清空可空字段；A5/T5/C3/R4/P2 改为 PATCH 接口 | 采用整体替换语义：前端每次提交完整表单 | 接口 A5/T5/C3/R4/P2 |

### 7.1 设计对齐补充确认（2026-12-15，决议 #22~#28）

- 提醒日期校验：保留“提醒日期不晚于截止日期”，同时新建或修改后不得早于今日（编辑未修改时保留原值）；均不满足返回 400。
- 多行文本上限：任务描述、注意事项及复盘各多行文本字段统一上限 2000 字符（库表仍为 `TEXT`，由接口校验控制）。
- 摘要字段：`D1.todayReview` 与 `ReviewBriefVO` 增加 `summary`（最多 100 字符，按固定优先级从已有文本字段截取，不新增数据库列）。
- 快捷改优先级：保留接口 T6，并在任务列表/详情页提供快捷入口。
- 被禁用账号已有 Token 请求返回 401，登录禁用仍返回 403。
- 个人资料编辑要求昵称非空 1~50，头像仅使用静态预设路径（不提供上传接口）；分类管理支持 `sortOrder` 设置；看板视图忽略状态筛选；页面与工程目录以交互设计说明和决议 #32/#34 为准（`backend/`、`frontend/`、`mobile/`，共 14 个页面）。

### 7.2 边界规则补充确认（2026-12-19，决议 #29~#31）

- 完成通知与完成时间：重复提交 `DONE` 幂等；回退后再次完成生成新的完成时间和完成通知。
- DONE 回退后的逾期提醒：允许对尚未发送且已逾期的 `OVERDUE` 提醒在事务提交后即时补发，已发送记录不重发。
- 禁用账号提醒扫描：跳过禁用账号并保留 `PENDING`，重新启用后恢复当前日期规则扫描。

