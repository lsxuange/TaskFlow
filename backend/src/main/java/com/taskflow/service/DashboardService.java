package com.taskflow.service;
import com.taskflow.mapper.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class DashboardService {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final NotificationService notifications;
    public DashboardService(JdbcTemplate jdbc,Clock clock,NotificationService notifications) { this.jdbc=jdbc;this.clock=clock;this.notifications=notifications; }
    @Transactional(readOnly=true)
    public Map<String,Object> summary(long user) {
        LocalDate today=LocalDate.now(clock);
        LocalDateTime start=today.atStartOfDay(),end=today.plusDays(1).atStartOfDay();
        String done="(complete_time>=? AND complete_time<?)";
        long completed=count("SELECT COUNT(*) FROM task WHERE user_id=? AND "+done,user,start,end);
        long denominator=count("SELECT COUNT(*) FROM task WHERE user_id=? AND (plan_date=? OR deadline=? OR "+done+")",user,today,today,start,end);
        var result=new LinkedHashMap<String,Object>();
        result.put("todayTodoCount",count("SELECT COUNT(*) FROM task WHERE user_id=? AND (plan_date=? OR deadline=?) AND status<>'DONE'",user,today,today));
        result.put("todayDoneCount",completed);
        result.put("overdueCount",count("SELECT COUNT(*) FROM task WHERE user_id=? AND deadline<? AND status<>'DONE'",user,today));
        result.put("todayCompletionRate",denominator==0?0.0:Math.round(completed*1000.0/denominator)/10.0);
        result.put("todayTasks",jdbc.query(TaskStore.SELECT_TASK+"WHERE t.user_id=? AND (t.plan_date=? OR t.deadline=?)"+TaskStore.ORDER_TASK,TaskStore::task,user,today,today));
        result.put("upcomingTasks",jdbc.query(TaskStore.SELECT_TASK+"WHERE t.user_id=? AND t.status<>'DONE' AND t.deadline>=? ORDER BY t.deadline, CASE t.priority WHEN 'URGENT' THEN 4 WHEN 'HIGH' THEN 3 WHEN 'MEDIUM' THEN 2 ELSE 1 END DESC,t.id DESC LIMIT 5",TaskStore::task,user,today));
        var reviews=jdbc.query("SELECT r.*,NULL task_title FROM review r WHERE r.user_id=? AND r.review_type='DAILY' AND r.review_date=?",new ReviewBriefMapper(),user,today);
        var review=new LinkedHashMap<String,Object>();
        review.put("exists",!reviews.isEmpty());review.put("reviewId",reviews.isEmpty()?null:reviews.get(0).id());review.put("summary",reviews.isEmpty()?null:reviews.get(0).summary());
        result.put("todayReview",review);result.put("unreadNotificationCount",notifications.unread(user));result.put("latestNotifications",notifications.latest(user));
        return result;
    }
    private long count(String sql,Object... args) { return jdbc.queryForObject(sql,Long.class,args); }
}
