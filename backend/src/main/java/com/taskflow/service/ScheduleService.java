package com.taskflow.service;

import static com.taskflow.dto.JsonFields.bad;
import com.taskflow.common.PageResult;
import com.taskflow.dto.JsonFields;
import com.taskflow.mapper.TaskStore;
import com.taskflow.vo.*;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ScheduleService {
    private final TaskStore store;
    public ScheduleService(TaskStore store) { this.store = store; }

    public List<ScheduleCountVO> month(long userId, Map<String, String> query) {
        if (!query.containsKey("year") || !query.containsKey("month")) throw bad("year 和 month 必填");
        int year = TaskService.integer(query, "year", 0, 1000, 9999);
        int month = TaskService.integer(query, "month", 0, 1, 12);
        YearMonth period = YearMonth.of(year, month);
        return store.schedule(userId, period.atDay(1), period.atEndOfMonth());
    }

    public List<ScheduleCountVO> week(long userId, String startDate) {
        LocalDate start = date(startDate);
        LocalDate end;
        try { end = start.plusDays(6); } catch (DateTimeException ex) { throw bad("日期超出范围"); }
        if (end.getYear() > 9999) throw bad("日期超出范围");
        return store.schedule(userId, start, end);
    }

    public ScheduleDayVO day(long userId, String value) {
        LocalDate date = date(value);
        List<TaskVO> tasks = store.day(userId, date);
        return new ScheduleDayVO(date, tasks.size(), tasks.stream().filter(t -> "DONE".equals(t.status())).count(), tasks);
    }

    public PageResult<TaskVO> unscheduled(long userId, Map<String, String> query) {
        int page = TaskService.integer(query, "page", 1, 1, Integer.MAX_VALUE);
        int size = TaskService.integer(query, "pageSize", 10, 1, 50);
        String where = "WHERE t.user_id=? AND t.plan_date IS NULL";
        List<Object> args = new ArrayList<>(); args.add(userId);
        if (query.containsKey("status")) {
            JsonFields.oneOf(query.get("status"), TaskService.STATUSES, "status");
            where += " AND t.status=?"; args.add(query.get("status"));
        }
        long total = store.count(where, args);
        return new PageResult<>(store.list(where, args, size, (long)(page - 1) * size), total, page, size);
    }

    private LocalDate date(String value) {
        if (value == null || !value.matches("\\d{4}-\\d{2}-\\d{2}")) throw bad("日期必填，格式为 yyyy-MM-dd");
        try {
            LocalDate date = LocalDate.parse(value);
            if (date.getYear() < 1000 || date.getYear() > 9999) throw bad("日期超出范围");
            return date;
        } catch (DateTimeException ex) { throw bad("日期无效"); }
    }
}
