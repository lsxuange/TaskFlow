-- ============================================================
-- TaskFlow 初始化数据脚本 data.sql
-- 依据：《TaskFlow-数据库设计草案.md》v0.4 §5 初始化数据说明
-- 前置：已执行 sql/schema.sql 建库建表；建议在干净库上执行一次
-- 账号说明（仅开发/演示环境使用）：
--   admin / admin123  （ADMIN，管理员）
--   demo  / demo123   （USER，演示用户，含分类/任务/提醒/通知/复盘示例）
-- 演示数据的日期以执行当天的 CURDATE() 为基准，便于各批次联调与截图
-- ============================================================

SET NAMES utf8mb4;
SET time_zone = '+08:00';
USE taskflow;

-- ---------- 1. 用户账号 ----------
INSERT INTO sys_user (id, username, password, nickname, avatar, role, status, create_time, update_time) VALUES
  (1, 'admin', '$2b$10$/41R3Ex6FatOpkMucAQro.tKCiDy.XQiWfgyA9dA4rCZ/pD3fKX46', '管理员',   NULL, 'ADMIN', 1, '2026-12-15 09:00:00', '2026-12-15 09:00:00'),
  (2, 'demo',  '$2b$10$cNZQ/x4AaqVhZBItVaZVdO7cuN8YVyWsrJfLKd3lkK4D1NltkectW', '演示用户', NULL, 'USER',  1, '2026-12-15 09:00:00', '2026-12-15 09:00:00');

-- ---------- 2. 用户个人设置 ----------
INSERT INTO user_setting (id, user_id, reminder_enabled, today_reminder_enabled, due_soon_reminder_enabled, overdue_reminder_enabled, default_task_view) VALUES
  (1, 1, 1, 1, 1, 1, 'LIST'),
  (2, 2, 1, 1, 1, 1, 'BOARD');

-- ---------- 3. 任务分类（注册默认：学习 / 工作 / 生活） ----------
INSERT INTO task_category (id, user_id, name, color, sort_order) VALUES
  (1, 2, '学习', '#4F7CFF', 1),
  (2, 2, '工作', '#FF8A3D', 2),
  (3, 2, '生活', '#34C77B', 3);

-- ---------- 4. 任务 ----------
INSERT INTO task (id, user_id, category_id, title, description, attention_notes, priority, status, plan_date, deadline, reminder_date, complete_time, create_time, update_time) VALUES
  -- 今日计划任务：TODAY + DUE_SOON + CUSTOM 三类待触发提醒
  (1, 2, 2, '整理 TaskFlow 接口联调清单',
   '梳理 48 个接口的联调顺序与依赖关系，输出检查表。',
   '注意 PATCH 局部更新与显式 null 清空的约定。',
   'HIGH', 'TODO', CURDATE(), CURDATE() + INTERVAL 2 DAY, CURDATE(), NULL,
   TIMESTAMP(CURDATE(), '08:30:00'), TIMESTAMP(CURDATE(), '08:30:00')),
  -- 今日进行中任务：对应一条已发送的 TODAY 提醒
  (2, 2, 1, '复习 MySQL 生成列与 CHECK 约束',
   NULL, NULL,
   'MEDIUM', 'IN_PROGRESS', CURDATE(), NULL, NULL, NULL,
   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:00:00'), TIMESTAMP(CURDATE(), '08:00:00')),
  -- 逾期未完成任务：对应一条待触发的 OVERDUE 提醒
  (3, 2, 3, '购置下周生活用品',
   '纸巾、洗衣液、水果。', NULL,
   'LOW', 'TODO', CURDATE() - INTERVAL 1 DAY, CURDATE() - INTERVAL 1 DAY, NULL, NULL,
   TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '10:00:00'), TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '10:00:00')),
  -- 昨日已完成任务：有完成时间与 TASK_DONE 通知
  (4, 2, 2, '提交批次 0 设计冻结材料',
   '完成 schema.sql、data.sql 初版并在干净库验证。', NULL,
   'URGENT', 'DONE', CURDATE() - INTERVAL 1 DAY, CURDATE() - INTERVAL 1 DAY, NULL,
   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '18:30:00'),
   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '09:00:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '18:30:00'));

-- ---------- 5. 任务状态变更历史 ----------
INSERT INTO task_status_log (id, task_id, user_id, from_status, to_status, create_time) VALUES
  (1, 1, 2, NULL,          'TODO',        TIMESTAMP(CURDATE(), '08:30:00')),
  (2, 2, 2, NULL,          'TODO',        TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:00:00')),
  (3, 2, 2, 'TODO',        'IN_PROGRESS', TIMESTAMP(CURDATE(), '08:00:00')),
  (4, 3, 2, NULL,          'TODO',        TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '10:00:00')),
  (5, 4, 2, NULL,          'TODO',        TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '09:00:00')),
  (6, 4, 2, 'TODO',        'IN_PROGRESS', TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '14:00:00')),
  (7, 4, 2, 'IN_PROGRESS', 'DONE',        TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '18:30:00'));

-- ---------- 6. 站内通知 ----------
INSERT INTO sys_notification (id, user_id, task_id, type, title, content, is_read, read_time, create_time) VALUES
  (1, 2, 4, 'TASK_DONE',   '任务已完成',     '任务「提交批次 0 设计冻结材料」已标记为完成。', 1, TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '19:00:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '18:30:00')),
  (2, 2, 2, 'TODAY_TASK',  '今日任务提醒',   '今日计划任务「复习 MySQL 生成列与 CHECK 约束」待处理。', 0, NULL, TIMESTAMP(CURDATE(), '08:00:00'));

-- ---------- 7. 任务提醒记录 ----------
INSERT INTO task_reminder (id, task_id, user_id, reminder_type, target_date, remind_date, status, notification_id, create_time, update_time) VALUES
  (1, 1, 2, 'TODAY',     CURDATE(),              CURDATE(),                       'PENDING',   NULL, TIMESTAMP(CURDATE(), '08:30:00'), TIMESTAMP(CURDATE(), '08:30:00')),
  (2, 1, 2, 'DUE_SOON',  CURDATE() + INTERVAL 2 DAY, CURDATE() + INTERVAL 1 DAY,  'PENDING',   NULL, TIMESTAMP(CURDATE(), '08:30:00'), TIMESTAMP(CURDATE(), '08:30:00')),
  (3, 1, 2, 'CUSTOM',    CURDATE(),              CURDATE(),                       'PENDING',   NULL, TIMESTAMP(CURDATE(), '08:30:00'), TIMESTAMP(CURDATE(), '08:30:00')),
  (4, 2, 2, 'TODAY',     CURDATE(),              CURDATE(),                       'SENT',      2,    TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:00:00'), TIMESTAMP(CURDATE(), '08:00:00')),
  (5, 3, 2, 'OVERDUE',   CURDATE() - INTERVAL 1 DAY, CURDATE(),                   'PENDING',   NULL, TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '10:00:00'), TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '10:00:00')),
  (6, 4, 2, 'TODAY',     CURDATE() - INTERVAL 1 DAY, CURDATE() - INTERVAL 1 DAY,   'CANCELLED', NULL, TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '09:00:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '18:30:00'));

-- ---------- 8. 复盘记录 ----------
-- 注意：daily_key 为数据库生成列，插入时不显式赋值
INSERT INTO review (id, user_id, review_type, task_id, title, review_date, background, target_result, actual_result, achievements, problems, lessons, improvement_plan, create_time, update_time) VALUES
  (1, 2, 'DAILY', NULL, NULL, CURDATE(),
   NULL, NULL,
   '接口筛选条件回归尚未开始',
   '完成数据库设计评审并输出建表脚本',
   '生成列唯一索引的写法需要确认 MySQL 版本',
   'CHECK 约束在 8.0.16 以下会被忽略，交付文档必须写明版本要求',
   '联调前先补齐测试数据',
   TIMESTAMP(CURDATE(), '21:00:00'), TIMESTAMP(CURDATE(), '21:00:00')),
  (2, 2, 'TASK', 4, '批次 0 设计冻结复盘', CURDATE() - INTERVAL 1 DAY,
   '需要将数据库、接口、交互、开发实施四份文档对齐并产出建表脚本',
   '产出一份可在干净库执行的 schema.sql 与 data.sql',
   '建表脚本已产出，验证脚本与演示数据待补充',
   '按决议 #22~#28 逐条核对字段上限与约束',
   '每日复盘唯一约束需要借助生成列才能落到数据库层',
   '唯一键冲突要在 Service 层转成 409，不能直接抛 500',
   '批次 1 开始前补充 data.sql 的演示账号',
   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '22:00:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '22:00:00'));
