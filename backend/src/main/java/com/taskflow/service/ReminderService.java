package com.taskflow.service;

import com.taskflow.vo.TaskVO;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Synchronizes records in the task transaction; delivery runs only after commit. */
@Service
public class ReminderService {
    private record Key(String type, LocalDate target) {}
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public ReminderService(JdbcTemplate jdbc, Clock clock, ApplicationEventPublisher events) {
        this.jdbc = jdbc; this.clock = clock; this.events = events;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void lockSettings(long userId) {
        jdbc.queryForMap("SELECT user_id FROM user_setting WHERE user_id=? FOR UPDATE", userId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void syncForTask(long userId, TaskVO task) {
        LocalDate today = LocalDate.now(clock);
        Map<Key, LocalDate> expected = new LinkedHashMap<>();
        var settings = jdbc.queryForMap("SELECT * FROM user_setting WHERE user_id=? FOR UPDATE", userId);
        if (!"DONE".equals(task.status()) && enabled(settings, "reminder_enabled")) {
            if (enabled(settings, "today_reminder_enabled"))
                future(expected, "TODAY", task.planDate(), task.planDate(), today);
            if (task.deadline() != null) {
                if (enabled(settings, "due_soon_reminder_enabled"))
                    future(expected, "DUE_SOON", task.deadline(), task.deadline().minusDays(1), today);
                if (enabled(settings, "overdue_reminder_enabled"))
                    expected.put(new Key("OVERDUE", task.deadline()), task.deadline().plusDays(1));
            }
            future(expected, "CUSTOM", task.reminderDate(), task.reminderDate(), today);
        }
        jdbc.query("SELECT id,reminder_type,target_date,status FROM task_reminder WHERE task_id=?",
                rs -> {
                    Key key = new Key(rs.getString("reminder_type"), rs.getObject("target_date", LocalDate.class));
                    if ("PENDING".equals(rs.getString("status")) && !expected.containsKey(key))
                        jdbc.update("UPDATE task_reminder SET status='CANCELLED',notification_id=NULL WHERE id=? AND status='PENDING'",
                                rs.getLong("id"));
                }, task.id());
        expected.forEach((key, date) -> jdbc.update("INSERT INTO task_reminder "
                        + "(task_id,user_id,reminder_type,target_date,remind_date,status) VALUES (?,?,?,?,?,'PENDING') "
                        + "ON DUPLICATE KEY UPDATE notification_id=IF(status='CANCELLED',NULL,notification_id),"
                        + "status=IF(status='CANCELLED','PENDING',status)",
                task.id(), userId, key.type(), key.target(), date));
        events.publishEvent(new ReminderDispatchService.TaskSaved(task.id()));
    }

    private static boolean enabled(Map<String, Object> setting, String key) {
        Object value = setting.get(key);
        return value instanceof Number number && number.intValue() == 1;
    }

    private static void future(Map<Key, LocalDate> expected, String type,
            LocalDate target, LocalDate date, LocalDate today) {
        if (target != null && !date.isBefore(today)) expected.put(new Key(type, target), date);
    }
}
