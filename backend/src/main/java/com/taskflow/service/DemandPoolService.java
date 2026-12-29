package com.taskflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.ErrorCode;
import com.taskflow.common.PageResult;
import com.taskflow.common.exception.BusinessException;
import com.taskflow.dto.DemandPoolScheduleRequest;
import com.taskflow.dto.JsonFields;
import com.taskflow.mapper.TaskStore;
import com.taskflow.vo.DemandPoolStatsVO;
import com.taskflow.vo.TaskVO;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.taskflow.dto.JsonFields.bad;
import static com.taskflow.dto.JsonFields.oneOf;

@Service
public class DemandPoolService {
    private static final String DEFAULT_ORDER = " ORDER BY t.create_time DESC,t.id DESC";
    private static final String PRIORITY_ORDER = " ORDER BY CASE t.priority WHEN 'URGENT' THEN 4 "
            + "WHEN 'HIGH' THEN 3 WHEN 'MEDIUM' THEN 2 ELSE 1 END DESC,t.create_time DESC,t.id DESC";
    private final TaskStore store;
    private final ReminderService reminders;

    public DemandPoolService(TaskStore store, ReminderService reminders) {
        this.store = store;
        this.reminders = reminders;
    }

    public PageResult<TaskVO> list(long userId, Map<String, String> query) {
        int page = TaskService.integer(query, "page", 1, 1, Integer.MAX_VALUE);
        int size = TaskService.integer(query, "pageSize", 10, 1, 50);
        Filter filter = filter(userId, query);
        long total = store.count(filter.sql(), filter.args());
        String sort = query.getOrDefault("sort", "created");
        if (!SetValues.SORTS.contains(sort)) throw bad("sort 无效");
        String order = "priority".equals(sort) ? PRIORITY_ORDER : DEFAULT_ORDER;
        return new PageResult<>(store.list(filter.sql(), filter.args(), size, (long) (page - 1) * size, order), total, page, size);
    }

    public DemandPoolStatsVO stats(long userId, Map<String, String> query) {
        Filter filter = filter(userId, query);
        Map<String, Long> statuses = complete(TaskService.STATUSES, store.countBy(filter.sql(), filter.args(), "status"));
        Map<String, Long> priorities = complete(TaskService.PRIORITIES, store.countBy(filter.sql(), filter.args(), "priority"));
        return new DemandPoolStatsVO(store.count(filter.sql(), filter.args()), statuses, priorities);
    }

    @Transactional
    public List<TaskVO> batchSchedule(long userId, JsonNode body) {
        DemandPoolScheduleRequest request = DemandPoolScheduleRequest.parse(body);
        reminders.lockSettings(userId);
        List<Long> ids = request.taskIds().stream().sorted().toList();
        List<TaskStore.OwnedTask> owned = new ArrayList<>();
        for (long id : ids) {
            TaskStore.OwnedTask item = store.find(id, true);
            if (item == null) throw new BusinessException(ErrorCode.NOT_FOUND, "任务不存在或已删除");
            if (item.userId() != userId) throw new BusinessException(ErrorCode.FORBIDDEN, "无权访问此任务");
            if ("DONE".equals(item.task().status())) throw bad("已完成任务不属于需求池");
            if (item.task().deadline() != null && request.planDate().isAfter(item.task().deadline()))
                throw bad("计划日期不能晚于截止日期");
            owned.add(item);
        }
        List<TaskVO> result = new ArrayList<>();
        for (TaskStore.OwnedTask item : owned) {
            store.planDate(item.task().id(), request.planDate());
            TaskVO updated = store.find(item.task().id(), false).task();
            reminders.syncForTask(userId, updated);
            result.add(updated);
        }
        return result;
    }

    private Filter filter(long userId, Map<String, String> query) {
        StringBuilder sql = new StringBuilder("WHERE t.user_id=? AND t.status<>'DONE'");
        List<Object> args = new ArrayList<>();
        args.add(userId);
        if (query.containsKey("priority")) {
            oneOf(query.get("priority"), TaskService.PRIORITIES, "priority");
            sql.append(" AND t.priority=?"); args.add(query.get("priority"));
        }
        if (query.containsKey("status")) {
            oneOf(query.get("status"), TaskService.STATUSES, "status");
            sql.append(" AND t.status=?"); args.add(query.get("status"));
        }
        if (query.containsKey("categoryId")) {
            long categoryId;
            try { categoryId = Long.parseLong(query.get("categoryId")); }
            catch (NumberFormatException ex) { throw bad("分类 ID 无效"); }
            if (categoryId < 1) throw bad("分类 ID 无效");
            sql.append(" AND EXISTS (SELECT 1 FROM task_category tc WHERE tc.id=t.category_id AND tc.user_id=? AND tc.id=?)");
            args.add(userId); args.add(categoryId);
        }
        if (query.containsKey("keyword") && !query.get("keyword").isBlank()) {
            String keyword = query.get("keyword");
            if (keyword.length() > 200) throw bad("关键词过长");
            String pattern = "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            sql.append(" AND (t.title LIKE ? ESCAPE '!' OR t.description LIKE ? ESCAPE '!')");
            args.add(pattern); args.add(pattern);
        }
        return new Filter(sql.toString(), args);
    }

    private static Map<String, Long> complete(Iterable<String> keys, Map<String, Long> values) {
        Map<String, Long> result = new LinkedHashMap<>();
        for (String key : keys) result.put(key, values.getOrDefault(key, 0L));
        return result;
    }

    private record Filter(String sql, List<Object> args) {}

    private static final class SetValues {
        private static final java.util.Set<String> SORTS = java.util.Set.of("created", "priority");
    }
}
