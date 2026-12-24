package com.taskflow.service;

import static com.taskflow.dto.JsonFields.bad;
import com.taskflow.mapper.ReviewBriefMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StatisticsService {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    public StatisticsService(JdbcTemplate jdbc, Clock clock) { this.jdbc=jdbc; this.clock=clock; }
    private long count(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }
    public Map<String,Object> overview(long user) {
        long total=count("SELECT COUNT(*) FROM task WHERE user_id=?",user);
        long done=count("SELECT COUNT(*) FROM task WHERE user_id=? AND status='DONE'",user);
        return Map.of("totalCount",total,"doneCount",done,
                "todoCount",count("SELECT COUNT(*) FROM task WHERE user_id=? AND status='TODO'",user),
                "inProgressCount",count("SELECT COUNT(*) FROM task WHERE user_id=? AND status='IN_PROGRESS'",user),
                "overdueCount",count("SELECT COUNT(*) FROM task WHERE user_id=? AND status<>'DONE' AND deadline<?",user,LocalDate.now(clock)),
                "completionRate", total==0 ? new BigDecimal("0.0") : BigDecimal.valueOf(done*100).divide(BigDecimal.valueOf(total),1,RoundingMode.HALF_UP));
    }
    public List<Map<String,Object>> trend(long user, String dimension) {
        LocalDate today=LocalDate.now(clock), first;
        int size;
        switch(dimension) {
            case "day" -> { size=7; first=today.minusDays(6); }
            case "week" -> { size=8; first=today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(7); }
            case "month" -> { size=6; first=today.withDayOfMonth(1).minusMonths(5); }
            default -> throw bad("dimension 必须为 day、week 或 month");
        }
        List<Map<String,Object>> result=new ArrayList<>();
        for(int i=0;i<size;i++) {
            LocalDate start=dimension.equals("day")?first.plusDays(i):dimension.equals("week")?first.plusWeeks(i):first.plusMonths(i);
            LocalDate end=dimension.equals("day")?start.plusDays(1):dimension.equals("week")?start.plusWeeks(1):start.plusMonths(1);
            String period=dimension.equals("day")?start.toString():dimension.equals("month")?start.toString().substring(0,7)
                    :String.format(Locale.ROOT,"%04d-W%02d",start.get(IsoFields.WEEK_BASED_YEAR),start.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
            result.add(Map.of("period",period,"startDate",start,"endDate",end.minusDays(1),"completedCount",
                    count("SELECT COUNT(*) FROM task WHERE user_id=? AND complete_time>=? AND complete_time<?",user,start.atStartOfDay(),end.atStartOfDay())));
        }
        return result;
    }
    public List<Map<String,Object>> priorities(long user) {
        List<Map<String,Object>> result=new ArrayList<>();
        for(String priority:List.of("URGENT","HIGH","MEDIUM","LOW")) result.add(Map.of("priority",priority,"count",
                count("SELECT COUNT(*) FROM task WHERE user_id=? AND priority=?",user,priority)));
        return result;
    }
    public Map<String,Object> reviews(long user) {
        LocalDate today=LocalDate.now(clock);
        Map<LocalDate,Long> counts=new HashMap<>();
        jdbc.query("SELECT review_date,COUNT(*) n FROM review WHERE user_id=? AND review_type='DAILY' AND review_date>=? AND review_date<? GROUP BY review_date",
                rs->{ counts.put(rs.getObject("review_date",LocalDate.class),rs.getLong("n")); },user,today.minusDays(29),today.plusDays(1));
        var dates=new ArrayList<Map<String,Object>>();
        for(int i=29;i>=0;i--) { LocalDate day=today.minusDays(i); dates.add(Map.of("date",day,"count",counts.getOrDefault(day,0L))); }
        return Map.of("totalCount",count("SELECT COUNT(*) FROM review WHERE user_id=?",user),
                "dailyCount",count("SELECT COUNT(*) FROM review WHERE user_id=? AND review_type='DAILY'",user),
                "taskCount",count("SELECT COUNT(*) FROM review WHERE user_id=? AND review_type='TASK'",user),
                "recentReviews",jdbc.query("SELECT r.*,t.title task_title FROM review r LEFT JOIN task t ON t.id=r.task_id AND t.user_id=r.user_id WHERE r.user_id=? ORDER BY r.review_date DESC,r.create_time DESC,r.id DESC LIMIT 5",new ReviewBriefMapper(),user),
                "dateDistribution",dates);
    }
}
