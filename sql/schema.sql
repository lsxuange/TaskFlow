-- ============================================================
-- TaskFlow 建库建表脚本 schema.sql
-- 依据：《TaskFlow-数据库设计草案.md》v0.4 §3 DDL + §7 已确认事项
-- 环境：MySQL 8.0.16+（CHECK 约束依赖 8.0.16+），InnoDB，utf8mb4
-- 用法：在干净环境执行 mysql -uroot -p < sql/schema.sql
--      随后执行 sql/data.sql 写入初始化数据
-- 表顺序：sys_user → task_category → task → sys_notification
--        → task_reminder → task_status_log → review → user_setting
-- ============================================================

SET NAMES utf8mb4;
SET time_zone = '+08:00';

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
  -- 说明：MySQL 不允许 CHECK 引用带 ON DELETE SET NULL 外键动作的列（ERROR 3823），
  --       因此“DAILY 复盘 task_id 必须为 NULL”不建库级 CHECK，由 Service 校验并在 DAILY 传入 taskId 时返回 400。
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
