package com.taskflow.mapper;

import com.taskflow.vo.CategoryVO;
import com.taskflow.vo.StatusLogVO;
import com.taskflow.vo.TaskVO;
import com.taskflow.vo.ReviewBriefVO;
import com.taskflow.vo.ScheduleCountVO;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** SQL persistence boundary; all user data is returned through explicit public VOs. */
@Repository
public class TaskStore {
    public record OwnedTask(long userId, TaskVO task) {}
    public record Category(long userId, CategoryVO category) {}
    public static final String SELECT_TASK = "SELECT t.*, c.name category_name FROM task t "
            + "LEFT JOIN task_category c ON c.id=t.category_id ";
    public static final String ORDER_TASK = " ORDER BY CASE t.priority WHEN 'URGENT' THEN 4 "
            + "WHEN 'HIGH' THEN 3 WHEN 'MEDIUM' THEN 2 ELSE 1 END DESC, "
            + "t.deadline IS NULL, t.deadline, t.create_time DESC, t.id DESC";
    private final JdbcTemplate jdbc;

    public TaskStore(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public OwnedTask find(long id, boolean lock) {
        // Lock only the task row: a LEFT JOIN lock can also lock category rows.
        if (lock) jdbc.queryForList("SELECT id FROM task WHERE id=? FOR UPDATE", id);
        List<OwnedTask> rows = jdbc.query(SELECT_TASK + "WHERE t.id=?",
                (rs, n) -> new OwnedTask(rs.getLong("user_id"), task(rs, n)), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<TaskVO> list(String where, List<Object> args, int limit, long offset) {
        return list(where, args, limit, offset, ORDER_TASK);
    }

    public List<TaskVO> list(String where, List<Object> args, int limit, long offset, String order) {
        var parameters = new java.util.ArrayList<>(args);
        parameters.add(limit);
        parameters.add(offset);
        return jdbc.query(SELECT_TASK + where + order + " LIMIT ? OFFSET ?",
                TaskStore::task, parameters.toArray());
    }

    public long count(String where, List<Object> args) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM task t " + where, Long.class, args.toArray());
    }

    public Map<String, Long> countBy(String where, List<Object> args, String column) {
        String safeColumn = switch (column) {
            case "status", "priority" -> column;
            default -> throw new IllegalArgumentException("unsupported aggregate column");
        };
        return jdbc.query("SELECT t." + safeColumn + " value, COUNT(*) total FROM task t " + where
                        + " GROUP BY t." + safeColumn,
                rs -> {
                    Map<String, Long> result = new LinkedHashMap<>();
                    while (rs.next()) result.put(rs.getString("value"), rs.getLong("total"));
                    return result;
                }, args.toArray());
    }

    public List<TaskVO> day(long userId, LocalDate date) {
        return jdbc.query(SELECT_TASK + "WHERE t.user_id=? AND t.plan_date=?" + ORDER_TASK,
                TaskStore::task, userId, date);
    }

    public List<ScheduleCountVO> schedule(long userId, LocalDate start, LocalDate end) {
        return jdbc.query("SELECT plan_date,COUNT(*) total,SUM(status='DONE') completed FROM task "
                        + "WHERE user_id=? AND plan_date BETWEEN ? AND ? GROUP BY plan_date ORDER BY plan_date",
                (rs, n) -> new ScheduleCountVO(rs.getObject("plan_date", LocalDate.class),
                        rs.getLong("total"), rs.getLong("completed")), userId, start, end);
    }

    public void planDate(long id, LocalDate date) {
        jdbc.update("UPDATE task SET plan_date=? WHERE id=?", date, id);
    }

    public List<ReviewBriefVO> reviews(long userId, long taskId) {
        return jdbc.query("SELECT r.*,t.title task_title FROM review r JOIN task t ON t.id=r.task_id "
                        + "WHERE r.user_id=? AND t.user_id=? AND r.task_id=? AND r.review_type='TASK' "
                        + "ORDER BY r.create_time DESC,r.id DESC", new ReviewBriefMapper(), userId, userId, taskId);
    }

    public long insert(long userId, TaskVO t) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement("INSERT INTO task "
                    + "(user_id,category_id,title,description,attention_notes,priority,status,plan_date,deadline,reminder_date) "
                    + "VALUES (?,?,?,?,?,?,'TODO',?,?,?)", java.sql.Statement.RETURN_GENERATED_KEYS);
            Object[] values = {userId, t.categoryId(), t.title(), t.description(), t.attentionNotes(),
                    t.priority(), t.planDate(), t.deadline(), t.reminderDate()};
            for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
            return statement;
        }, key);
        return key.getKey().longValue();
    }

    public void update(TaskVO t) {
        jdbc.update("UPDATE task SET category_id=?,title=?,description=?,attention_notes=?,priority=?,"
                        + "plan_date=?,deadline=?,reminder_date=? WHERE id=?",
                t.categoryId(), t.title(), t.description(), t.attentionNotes(), t.priority(),
                t.planDate(), t.deadline(), t.reminderDate(), t.id());
    }

    public void status(long id, String status, LocalDateTime completeTime) {
        jdbc.update("UPDATE task SET status=?,complete_time=? WHERE id=?", status, completeTime, id);
    }

    public void priority(long id, String priority) {
        jdbc.update("UPDATE task SET priority=? WHERE id=?", priority, id);
    }

    public void log(long taskId, long userId, String from, String to) {
        jdbc.update("INSERT INTO task_status_log (task_id,user_id,from_status,to_status) VALUES (?,?,?,?)",
                taskId, userId, from, to);
    }

    public List<StatusLogVO> logs(long id) {
        return jdbc.query("SELECT * FROM task_status_log WHERE task_id=? ORDER BY create_time DESC,id DESC",
                (rs, n) -> new StatusLogVO(rs.getLong("id"), rs.getString("from_status"),
                        rs.getString("to_status"), time(rs, "create_time")), id);
    }

    public void completed(long id, long userId, String title) {
        jdbc.update("INSERT INTO sys_notification (user_id,task_id,type,title,content) "
                        + "VALUES (?,?,'TASK_DONE','任务已完成',?)", userId, id, "已完成任务：" + title);
    }

    public void delete(long id) { jdbc.update("DELETE FROM task WHERE id=?", id); }

    public List<CategoryVO> categories(long userId) {
        return jdbc.query("SELECT c.*, (SELECT COUNT(*) FROM task t WHERE t.category_id=c.id) task_count "
                        + "FROM task_category c WHERE c.user_id=? ORDER BY c.sort_order,c.id",
                TaskStore::category, userId);
    }

    public Category category(long id, boolean lock) {
        List<Category> rows = jdbc.query("SELECT c.*,0 task_count FROM task_category c WHERE c.id=?"
                        + (lock ? " FOR UPDATE" : ""),
                (rs, n) -> new Category(rs.getLong("user_id"), category(rs, n)), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long createCategory(long userId, String name, String color, int order) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement("INSERT INTO task_category "
                    + "(user_id,name,color,sort_order) VALUES (?,?,?,?)", java.sql.Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, userId);
            statement.setString(2, name);
            statement.setString(3, color);
            statement.setInt(4, order);
            return statement;
        }, key);
        return key.getKey().longValue();
    }

    public void updateCategory(long id, String name, String color, int order) {
        jdbc.update("UPDATE task_category SET name=?,color=?,sort_order=? WHERE id=?", name, color, order, id);
    }

    public void deleteCategory(long id) { jdbc.update("DELETE FROM task_category WHERE id=?", id); }

    private static CategoryVO category(ResultSet rs, int n) throws SQLException {
        return new CategoryVO(rs.getLong("id"), rs.getString("name"), rs.getString("color"),
                rs.getInt("sort_order"), rs.getLong("task_count"));
    }

    public static TaskVO task(ResultSet rs, int n) throws SQLException {
        return new TaskVO(rs.getLong("id"), rs.getObject("category_id", Long.class),
                rs.getString("category_name"), rs.getString("title"), rs.getString("description"),
                rs.getString("attention_notes"), rs.getString("priority"), rs.getString("status"),
                rs.getObject("plan_date", LocalDate.class), rs.getObject("deadline", LocalDate.class),
                rs.getObject("reminder_date", LocalDate.class), time(rs, "complete_time"),
                time(rs, "create_time"), time(rs, "update_time"));
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
