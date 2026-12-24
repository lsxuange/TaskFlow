package com.taskflow.service;

import static com.taskflow.dto.JsonFields.bad;
import static com.taskflow.dto.JsonFields.oneOf;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.ErrorCode;
import com.taskflow.common.PageResult;
import com.taskflow.common.exception.BusinessException;
import com.taskflow.dto.JsonFields;
import com.taskflow.mapper.TaskStore;
import com.taskflow.vo.StatusLogVO;
import com.taskflow.vo.TaskVO;
import com.taskflow.vo.ReviewBriefVO;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {
    public static final Set<String> STATUSES = Set.of("TODO", "IN_PROGRESS", "DONE");
    public static final Set<String> PRIORITIES = Set.of("URGENT", "HIGH", "MEDIUM", "LOW");
    private static final Set<String> FIELDS = Set.of("title", "description", "attentionNotes", "categoryId",
            "priority", "planDate", "deadline", "reminderDate");
    private final TaskStore store;
    private final ReminderService reminders;
    private final Clock clock;

    public TaskService(TaskStore store, ReminderService reminders, Clock clock) {
        this.store = store; this.reminders = reminders; this.clock = clock;
    }

    public TaskVO get(long userId, long id) { return require(userId, id, false); }

    @Transactional
    public TaskVO create(long userId, JsonNode body) {
        reminders.lockSettings(userId);
        TaskVO task = merge(userId, null, body);
        long id = store.insert(userId, task);
        store.log(id, userId, null, "TODO");
        TaskVO created = require(userId, id, false);
        reminders.syncForTask(userId, created);
        return created;
    }

    @Transactional
    public TaskVO update(long userId, long id, JsonNode body) {
        reminders.lockSettings(userId);
        TaskVO current = require(userId, id, true);
        store.update(merge(userId, current, body));
        TaskVO updated = require(userId, id, false);
        reminders.syncForTask(userId, updated);
        return updated;
    }

    @Transactional
    public TaskVO priority(long userId, long id, JsonNode body) {
        require(userId, id, true);
        JsonFields fields = new JsonFields(body, Set.of("priority"));
        String value = oneOf(fields.text("priority", null, false, 20), PRIORITIES, "priority");
        store.priority(id, value);
        return require(userId, id, false);
    }

    @Transactional
    public TaskVO status(long userId, long id, JsonNode body) {
        reminders.lockSettings(userId);
        TaskVO current = require(userId, id, true);
        JsonFields fields = new JsonFields(body, Set.of("status"));
        String value = oneOf(fields.text("status", null, false, 20), STATUSES, "status");
        // The row lock serializes concurrent requests, including duplicate completion requests.
        if (current.status().equals(value)) return current;
        store.status(id, value, "DONE".equals(value) ? LocalDateTime.now(clock).withNano(0) : null);
        store.log(id, userId, current.status(), value);
        if ("DONE".equals(value)) store.completed(id, userId, current.title());
        TaskVO updated = require(userId, id, false);
        reminders.syncForTask(userId, updated);
        return updated;
    }

    @Transactional
    public void delete(long userId, long id) {
        require(userId, id, true);
        store.delete(id);
    }

    public List<StatusLogVO> logs(long userId, long id) {
        require(userId, id, false);
        return store.logs(id);
    }

    @Transactional
    public TaskVO planDate(long userId, long id, JsonNode body) {
        reminders.lockSettings(userId);
        TaskVO current = require(userId, id, true);
        JsonFields fields = new JsonFields(body, Set.of("planDate"));
        if (!fields.has("planDate")) throw bad("planDate 字段必须出现");
        LocalDate date = fields.date("planDate", null);
        if (date != null && current.deadline() != null && date.isAfter(current.deadline()))
            throw bad("计划日期不能晚于截止日期");
        store.planDate(id, date);
        TaskVO updated = require(userId, id, false);
        // Delivery listens after this transaction commits, so a rolled-back plan change cannot notify.
        reminders.syncForTask(userId, updated);
        return updated;
    }

    @Transactional(readOnly = true)
    public List<ReviewBriefVO> reviews(long userId, long id) {
        require(userId, id, false);
        return store.reviews(userId, id);
    }

    public PageResult<TaskVO> list(long userId, Map<String, String> query) {
        int page = integer(query, "page", 1, 1, Integer.MAX_VALUE);
        int pageSize = integer(query, "pageSize", 10, 1, 50);
        Filter filter = filter(userId, query, true);
        long total = store.count(filter.sql(), filter.args());
        return new PageResult<>(store.list(filter.sql(), filter.args(), pageSize, (long)(page - 1) * pageSize),
                total, page, pageSize);
    }

    public Map<String, Object> board(long userId, Map<String, String> query) {
        int limit = integer(query, "limit", 100, 1, 200);
        Filter filter = filter(userId, query, false);
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String status : List.of("TODO", "IN_PROGRESS", "DONE")) {
            var args = new ArrayList<>(filter.args()); args.add(status);
            String where = filter.sql() + " AND t.status=?";
            result.put(status, store.list(where, args, limit, 0));
            counts.put(status, store.count(where, args));
        }
        result.put("counts", counts);
        return result;
    }

    private TaskVO merge(long userId, TaskVO old, JsonNode body) {
        JsonFields f = new JsonFields(body, FIELDS);
        String title = f.text("title", old == null ? null : old.title(), false, 200);
        if (title == null) throw bad("任务名称不能为空");
        String description = f.text("description", old == null ? null : old.description(), true, 2000);
        String notes = f.text("attentionNotes", old == null ? null : old.attentionNotes(), true, 2000);
        Long categoryId = f.id("categoryId", old == null ? null : old.categoryId());
        if (categoryId != null) {
            var category = store.category(categoryId, false);
            if (category == null || category.userId() != userId) throw bad("分类不存在或不属于当前用户");
        }
        String priority = oneOf(f.text("priority", old == null ? "MEDIUM" : old.priority(), false, 20),
                PRIORITIES, "priority");
        LocalDate plan = f.date("planDate", old == null ? null : old.planDate());
        LocalDate deadline = f.date("deadline", old == null ? null : old.deadline());
        LocalDate reminder = f.date("reminderDate", old == null ? null : old.reminderDate());
        if (plan != null && deadline != null && deadline.isBefore(plan)) throw bad("截止日期不能早于计划日期");
        if (reminder != null && deadline != null && reminder.isAfter(deadline)) throw bad("提醒日期不能晚于截止日期");
        if (reminder != null && (old == null || (f.has("reminderDate") && !reminder.equals(old.reminderDate())))
                && reminder.isBefore(LocalDate.now(clock))) throw bad("提醒日期不能早于今日");
        if (deadline != null && deadline.equals(LocalDate.of(9999, 12, 31))) throw bad("截止日期超出提醒支持范围");
        return new TaskVO(old == null ? null : old.id(), categoryId, null, title, description, notes,
                priority, old == null ? "TODO" : old.status(), plan, deadline, reminder,
                old == null ? null : old.completeTime(), old == null ? null : old.createTime(),
                old == null ? null : old.updateTime());
    }

    private TaskVO require(long userId, long id, boolean lock) {
        var owned = store.find(id, lock);
        if (owned == null) throw new BusinessException(ErrorCode.NOT_FOUND, "任务不存在或已删除");
        if (owned.userId() != userId) throw new BusinessException(ErrorCode.FORBIDDEN, "无权访问此任务");
        return owned.task();
    }

    private record Filter(String sql, List<Object> args) {}

    private Filter filter(long userId, Map<String, String> query, boolean includeStatus) {
        StringBuilder sql = new StringBuilder("WHERE t.user_id=?");
        List<Object> args = new ArrayList<>(); args.add(userId);
        for (String field : List.of("priority", "status")) {
            if ("status".equals(field) && !includeStatus) continue;
            if (query.containsKey(field)) {
                oneOf(query.get(field), "status".equals(field) ? STATUSES : PRIORITIES, field);
                sql.append(" AND t.").append(field).append("=?"); args.add(query.get(field));
            }
        }
        if (query.containsKey("categoryId")) {
            try {
                long id = Long.parseLong(query.get("categoryId"));
                if (id < 1) throw bad("分类 ID 无效");
                sql.append(" AND t.category_id=?"); args.add(id);
            } catch (NumberFormatException ex) { throw bad("分类 ID 无效"); }
        }
        if (query.containsKey("keyword") && !query.get("keyword").isBlank()) {
            String keyword = query.get("keyword");
            if (keyword.length() > 200) throw bad("关键词过长");
            String pattern = "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            sql.append(" AND (t.title LIKE ? ESCAPE '!' OR t.description LIKE ? ESCAPE '!')");
            args.add(pattern); args.add(pattern);
        }
        String dateField = query.get("dateField");
        if (dateField == null && (query.containsKey("startDate") || query.containsKey("endDate")))
            throw bad("日期筛选需要 dateField");
        if (dateField != null) {
            String column = switch (dateField) {
                case "plan" -> "plan_date"; case "deadline" -> "deadline"; case "reminder" -> "reminder_date";
                default -> throw bad("dateField 无效");
            };
            LocalDate start = queryDate(query.get("startDate"));
            LocalDate end = queryDate(query.get("endDate"));
            if (start != null && end != null && start.isAfter(end)) throw bad("开始日期不能晚于结束日期");
            if (start != null) { sql.append(" AND t.").append(column).append(">=?"); args.add(start); }
            if (end != null) { sql.append(" AND t.").append(column).append("<=?"); args.add(end); }
        }
        return new Filter(sql.toString(), args);
    }

    private static LocalDate queryDate(String value) {
        if (value == null) return null;
        try {
            if (!value.matches("\\d{4}-\\d{2}-\\d{2}")) throw bad("日期格式应为 yyyy-MM-dd");
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) { throw bad("日期无效"); }
    }

    static int integer(Map<String, String> query, String key, int fallback, int min, int max) {
        if (!query.containsKey(key)) return fallback;
        try {
            int value = Integer.parseInt(query.get(key));
            if (value < min || value > max) throw bad(key + " 超出范围");
            return value;
        } catch (NumberFormatException ex) { throw bad(key + " 必须为整数"); }
    }
}
