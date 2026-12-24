package com.taskflow.service;

import java.time.Clock;
import java.time.LocalDate;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.event.TransactionalEventListener;

/** Every task dispatch uses its own transaction, including after-commit delivery. */
@Service
@EnableScheduling
public class ReminderDispatchService {
    public record TaskSaved(long taskId) {}
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final TransactionTemplate transaction;
    public ReminderDispatchService(JdbcTemplate jdbc, Clock clock, PlatformTransactionManager manager) {
        this.jdbc = jdbc; this.clock = clock;
        transaction = new TransactionTemplate(manager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    @TransactionalEventListener
    public void saved(TaskSaved event) { safelyDispatch(event.taskId()); }

    @Scheduled(cron = "0 0 8 * * ?", zone = "Asia/Shanghai")
    public void scan() {
        LocalDate today = LocalDate.now(clock);
        jdbc.queryForList("SELECT DISTINCT task_id FROM task_reminder WHERE status='PENDING' "
                + "AND (remind_date=? OR (reminder_type='OVERDUE' AND remind_date<=?))",
                Long.class, today, today).forEach(this::safelyDispatch);
    }
    private void safelyDispatch(long taskId) {
        try { dispatch(taskId); }
        catch (RuntimeException e) {
            LoggerFactory.getLogger(getClass()).error("Reminder delivery failed for task {}; pending records remain retryable", taskId, e);
        }
    }
    public void dispatch(long taskId) {
        var owners = jdbc.queryForList("SELECT user_id FROM task WHERE id=?", Long.class, taskId);
        if (owners.isEmpty()) return;
        transaction.executeWithoutResult(status -> {
            var settings = jdbc.queryForMap("SELECT * FROM user_setting WHERE user_id=? FOR UPDATE", owners.get(0));
            var tasks = jdbc.queryForList("SELECT * FROM task WHERE id=? FOR UPDATE", taskId);
            if (tasks.isEmpty()) return;
            var task = tasks.get(0);
            long userId = ((Number) task.get("user_id")).longValue();
            var user = jdbc.queryForMap("SELECT status FROM sys_user WHERE id=?", userId);
            if (!enabled(user.get("status"))) return;
            LocalDate today = LocalDate.now(clock);
            var reminders = jdbc.queryForList("SELECT * FROM task_reminder WHERE task_id=? AND status='PENDING' FOR UPDATE", taskId);
            for (var reminder : reminders) {
                long id = ((Number) reminder.get("id")).longValue();
                String type = (String) reminder.get("reminder_type");
                String setting = switch(type) {
                    case "TODAY" -> "today_reminder_enabled";
                    case "DUE_SOON" -> "due_soon_reminder_enabled";
                    case "OVERDUE" -> "overdue_reminder_enabled";
                    default -> "reminder_enabled";
                };
                if ("DONE".equals(task.get("status")) || !enabled(settings.get("reminder_enabled")) || !enabled(settings.get(setting))) {
                    jdbc.update("UPDATE task_reminder SET status='CANCELLED' WHERE id=? AND status='PENDING'", id);
                    continue;
                }
                LocalDate date = ((java.sql.Date) reminder.get("remind_date")).toLocalDate();
                if (!(date.equals(today) || ("OVERDUE".equals(type) && !date.isAfter(today)))) continue;
                if (jdbc.update("UPDATE task_reminder SET status='SENT' WHERE id=? AND status='PENDING'", id) != 1) continue;
                String notificationType = switch(type) { case "TODAY" -> "TODAY_TASK"; case "CUSTOM" -> "TASK_REMINDER"; default -> type; };
                String title = switch(type) { case "TODAY" -> "今日任务"; case "DUE_SOON" -> "任务即将到期"; case "OVERDUE" -> "任务已逾期"; default -> "任务提醒"; };
                GeneratedKeyHolder key = new GeneratedKeyHolder();
                jdbc.update(connection -> {
                    var statement = connection.prepareStatement("INSERT INTO sys_notification (user_id,task_id,type,title,content) VALUES (?,?,?,?,?)", java.sql.Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, userId); statement.setLong(2, taskId);
                    statement.setString(3, notificationType); statement.setString(4, title);
                    statement.setString(5, title + "：" + task.get("title"));
                    return statement;
                }, key);
                jdbc.update("UPDATE task_reminder SET notification_id=? WHERE id=?", key.getKey(), id);
            }
        });
    }
    private static boolean enabled(Object value) {
        return value instanceof Boolean b ? b : value instanceof Number n && n.intValue() == 1;
    }
}
