package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import com.taskflow.service.ReminderDispatchService;
import com.taskflow.service.TaskService;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.KeyHolder;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.util.concurrent.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest @AutoConfigureMockMvc @Import(Batch4IntegrationTest.FixedTime.class)
class Batch4IntegrationTest {
    @TestConfiguration(proxyBeanMethods=false) static class FixedTime {
        @Bean @Primary Clock fixedClock() { return Clock.fixed(Instant.parse("2030-04-15T02:00:00Z"),ZoneId.of("Asia/Shanghai")); }
    }
    record User(long id,String token) {}
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoSpyBean JdbcTemplate jdbc;
    @MockitoSpyBean ReminderDispatchService dispatch;
    @Autowired TaskService taskService;
    @Autowired PlatformTransactionManager manager;
    List<Long> users=new ArrayList<>();
    @BeforeEach void isolateScheduledScan() {
        // The development database is shared: scan the real candidate query, but deliver only fixture users.
        doAnswer(invocation -> {
            long taskId=invocation.getArgument(0);
            var owners=jdbc.queryForList("SELECT user_id FROM task WHERE id=?",Long.class,taskId);
            if(!owners.isEmpty()&&users.contains(owners.get(0)))return invocation.callRealMethod();
            return null;
        }).when(dispatch).dispatch(anyLong());
    }
    @AfterEach void cleanup(){users.forEach(id->jdbc.update("DELETE FROM sys_user WHERE id=?",id));}
    JsonNode call(MockHttpServletRequestBuilder req,Object body,User user,int code)throws Exception{
        if(user!=null)req.header("Authorization","Bearer "+user.token());
        if(body!=null)req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        var result=mvc.perform(req).andExpect(status().is(code)).andReturn().getResponse();
        JsonNode root=json.readTree(result.getContentAsByteArray());assertThat(root.path("code").asInt()).isEqualTo(code);return root.path("data");
    }
    User user()throws Exception{
        String name="tf4"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        long id=call(post("/api/auth/register"),Map.of("username",name,"password","test123"),null,200).path("id").asLong();users.add(id);
        return new User(id,call(post("/api/auth/login"),Map.of("username",name,"password","test123"),null,200).path("token").asText());
    }
    @Test void notificationsArePrivatePagedAndIdempotentlyMarkedReadAndDashboardAggregates()throws Exception{
        User u=user(),other=user();
        long task=call(post("/api/tasks"),Map.of("title","今日计划","planDate","2030-04-15"),u,200).path("id").asLong();
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=? AND reminder_type='TODAY'",String.class,task)).isEqualTo("SENT");
        JsonNode page=call(get("/api/notifications?page=1&pageSize=1"),null,u,200);
        assertThat(page.path("total").asLong()).isEqualTo(1);assertThat(page.path("records").get(0).path("taskId").asLong()).isEqualTo(task);
        long notification=page.path("records").get(0).path("id").asLong();
        call(get("/api/notifications/"+notification),null,other,403);
        call(put("/api/notifications/"+notification+"/read"),null,u,200);
        var first=jdbc.queryForObject("SELECT read_time FROM sys_notification WHERE id=?",java.time.LocalDateTime.class,notification);
        call(put("/api/notifications/"+notification+"/read"),null,u,200);
        assertThat(jdbc.queryForObject("SELECT read_time FROM sys_notification WHERE id=?",java.time.LocalDateTime.class,notification)).isEqualTo(first);
        assertThat(call(get("/api/notifications/unread-count"),null,u,200).path("count").asInt()).isZero();
        JsonNode dashboard=call(get("/api/dashboard/summary"),null,u,200);
        assertThat(dashboard.path("todayTodoCount").asInt()).isEqualTo(1);
        assertThat(dashboard.path("todayTasks").size()).isEqualTo(1);
        assertThat(dashboard.path("todayCompletionRate").asDouble()).isZero();
        assertThat(dashboard.path("latestNotifications").size()).isEqualTo(1);
        call(put("/api/notifications/read-all"),null,u,200);
        call(get("/api/notifications?isRead=invalid"),null,u,400);
    }
    @Test void scheduledScanSendsDueReminderOnce()throws Exception{
        User u=user();
        long task=call(post("/api/tasks"),Map.of("title","扫描提醒"),u,200).path("id").asLong();
        jdbc.update("INSERT INTO task_reminder (task_id,user_id,reminder_type,target_date,remind_date,status) VALUES (?,?,'CUSTOM','2030-04-15','2030-04-15','PENDING')",task,u.id());
        dispatch.scan();dispatch.scan();
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=? AND reminder_type='CUSTOM'",String.class,task)).isEqualTo("SENT");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE task_id=? AND type='TASK_REMINDER'",Long.class,task)).isEqualTo(1);
    }
    long task(User u,Map<String,Object> body)throws Exception {
        return call(post("/api/tasks"),body,u,200).path("id").asLong();
    }
    long count(long task) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE task_id=?",Long.class,task);
    }
    void pending(User u,long task,String type,String target,String date) {
        jdbc.update("INSERT INTO task_reminder (task_id,user_id,reminder_type,target_date,remind_date,status) VALUES (?,?,?,?,?,'PENDING')",task,u.id(),type,target,date);
    }
    @Test void allFourTypesDispatchOnlyOnEligibleDatesAndRetainNotificationLinks()throws Exception {
        User u=user();
        long today=task(u,Map.of("title","今天","planDate","2030-04-15"));
        long soon=task(u,Map.of("title","明天截止","deadline","2030-04-16"));
        long overdue=task(u,Map.of("title","早已逾期","deadline","2030-04-10"));
        long custom=task(u,Map.of("title","自定义","reminderDate","2030-04-15"));
        assertThat(jdbc.queryForList("SELECT type FROM sys_notification WHERE user_id=? ORDER BY id",String.class,u.id()))
                .containsExactly("TODAY_TASK","DUE_SOON","OVERDUE","TASK_REMINDER");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder r JOIN sys_notification n ON n.id=r.notification_id WHERE r.user_id=? AND r.status='SENT'",Long.class,u.id())).isEqualTo(4);
        long stale=task(u,Map.of("title","历史记录"));
        pending(u,stale,"TODAY","2030-04-14","2030-04-14");
        pending(u,stale,"CUSTOM","2030-04-14","2030-04-14");
        pending(u,stale,"DUE_SOON","2030-04-15","2030-04-14");
        pending(u,stale,"OVERDUE","2030-04-15","2030-04-16");
        dispatch.dispatch(stale);
        assertThat(count(stale)).isZero();
        for(long id:List.of(today,soon,overdue,custom)){
            call(patch("/api/tasks/"+id),Map.of("title","修改名称"),u,200);
            dispatch.dispatch(id);
            assertThat(count(id)).isEqualTo(1);
        }
    }
    @Test void concurrentDispatchAndTaskCommitCallbacksCannotDuplicateNotifications()throws Exception {
        User u=user();long id=task(u,Map.of("title","并发"));
        pending(u,id,"CUSTOM","2030-04-15","2030-04-15");
        var pool=Executors.newFixedThreadPool(4);
        try {
            var futures=new ArrayList<Future<?>>();
            for(int i=0;i<8;i++)futures.add(pool.submit(()->dispatch.dispatch(id)));
            for(var future:futures)future.get(20,TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
        assertThat(count(id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=?",String.class,id)).isEqualTo("SENT");
    }
    @Test void failedNotificationInsertRollsBackClaimAndCanRetry()throws Exception {
        User u=user();long id=task(u,Map.of("title","失败恢复"));
        pending(u,id,"CUSTOM","2030-04-15","2030-04-15");
        doAnswer(invocation->{
            invocation.callRealMethod();
            throw new org.springframework.dao.DataAccessResourceFailureException("batch4 injected failure after insert");
        }).when(jdbc).update(any(PreparedStatementCreator.class),any(KeyHolder.class));
        try {
            assertThatThrownBy(()->dispatch.dispatch(id)).hasMessageContaining("injected failure");
            assertThat(count(id)).isZero();
            assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=?",String.class,id)).isEqualTo("PENDING");
            assertThat(jdbc.queryForObject("SELECT notification_id FROM task_reminder WHERE task_id=?",Long.class,id)).isNull();
        }finally{doCallRealMethod().when(jdbc).update(any(PreparedStatementCreator.class),any(KeyHolder.class));}
        dispatch.dispatch(id);
        assertThat(count(id)).isEqualTo(1);
    }
    @Test void outerTaskRollbackDoesNotDeliverAndOverdueRollbackRestoresOnlyUnsentReminder()throws Exception {
        User u=user();long id=task(u,Map.of("title","事务"));
        new TransactionTemplate(manager).executeWithoutResult(status->{
            taskService.update(u.id(),id,json.valueToTree(Map.of("reminderDate","2030-04-15")));
            assertThat(count(id)).isZero();
            status.setRollbackOnly();
        });
        assertThat(count(id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder WHERE task_id=?",Long.class,id)).isZero();
        jdbc.update("UPDATE sys_user SET status=0 WHERE id=?",u.id());
        // A disabled user's pending reminders are preserved and not sent.
        pending(u,id,"OVERDUE","2030-04-10","2030-04-11");
        dispatch.dispatch(id);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=?",String.class,id)).isEqualTo("PENDING");
        assertThat(count(id)).isZero();
        jdbc.update("UPDATE sys_user SET status=1 WHERE id=?",u.id());
        jdbc.update("UPDATE task SET deadline='2030-04-10',status='DONE' WHERE id=?",id);
        dispatch.dispatch(id);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=?",String.class,id)).isEqualTo("CANCELLED");
        call(patch("/api/tasks/"+id+"/status"),Map.of("status","TODO"),u,200);
        assertThat(count(id)).isEqualTo(1);
        call(patch("/api/tasks/"+id+"/status"),Map.of("status","DONE"),u,200);
        call(patch("/api/tasks/"+id+"/status"),Map.of("status","TODO"),u,200);
        assertThat(count(id)).isEqualTo(2); // one overdue and one completion notification
    }
    @Test void disabledSettingsCancelPendingAndCompletionNotificationIgnoresSwitch()throws Exception {
        User u=user();long id=task(u,Map.of("title","开关"));
        pending(u,id,"TODAY","2030-04-15","2030-04-15");
        pending(u,id,"DUE_SOON","2030-04-16","2030-04-15");
        pending(u,id,"OVERDUE","2030-04-10","2030-04-11");
        pending(u,id,"CUSTOM","2030-04-15","2030-04-15");
        jdbc.update("UPDATE user_setting SET today_reminder_enabled=0,due_soon_reminder_enabled=0,overdue_reminder_enabled=0 WHERE user_id=?",u.id());
        dispatch.dispatch(id);
        assertThat(count(id)).isEqualTo(1); // custom depends on the master switch only
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder WHERE task_id=? AND status='CANCELLED'",Long.class,id)).isEqualTo(3);
        pending(u,id,"CUSTOM","2030-04-16","2030-04-15");
        jdbc.update("UPDATE user_setting SET reminder_enabled=0 WHERE user_id=?",u.id());
        dispatch.dispatch(id);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder WHERE task_id=? AND status='PENDING'",Long.class,id)).isZero();
        call(patch("/api/tasks/"+id+"/status"),Map.of("status","DONE"),u,200);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE task_id=? AND type='TASK_DONE'",Long.class,id)).isEqualTo(1);
    }
    @Test void dashboardUsesUnionCompletionTimeBoundariesStableUpcomingAndUnicodeReviewSummary()throws Exception {
        User u=user(),other=user();
        long both=task(u,Map.of("title","双重今日","planDate","2030-04-15","deadline","2030-04-15"));
        long outside=task(u,Map.of("title","非今日计划完成"));
        call(patch("/api/tasks/"+outside+"/status"),Map.of("status","DONE"),u,200);
        long old=task(u,Map.of("title","昨日完成","planDate","2030-04-15"));
        jdbc.update("UPDATE task SET status='DONE',complete_time='2030-04-14 23:59:59' WHERE id=?",old);
        long midnight=task(u,Map.of("title","零点完成"));
        jdbc.update("UPDATE task SET status='DONE',complete_time='2030-04-15 00:00:00' WHERE id=?",midnight);
        long tomorrow=task(u,Map.of("title","次日零点"));
        jdbc.update("UPDATE task SET status='DONE',complete_time='2030-04-16 00:00:00' WHERE id=?",tomorrow);
        task(u,Map.of("title","逾期","deadline","2030-04-14"));
        for(int i=0;i<6;i++)task(u,Map.of("title","将到期"+i,"deadline","2030-04-16","priority",i==0?"URGENT":"LOW"));
        task(other,Map.of("title","他人今日","planDate","2030-04-15"));
        String lessons="😀".repeat(105);
        jdbc.update("INSERT INTO review (user_id,review_type,review_date,lessons,achievements) VALUES (?,'DAILY','2030-04-15',?,'次优先内容')",u.id(),lessons);
        JsonNode result=call(get("/api/dashboard/summary"),null,u,200);
        assertThat(result.path("todayTasks").size()).isEqualTo(2);
        assertThat(result.path("todayTodoCount").asInt()).isEqualTo(1);
        assertThat(result.path("todayDoneCount").asInt()).isEqualTo(2);
        assertThat(result.path("todayCompletionRate").asDouble()).isEqualTo(50.0);
        assertThat(result.path("overdueCount").asInt()).isEqualTo(1);
        assertThat(result.path("upcomingTasks").size()).isEqualTo(5);
        assertThat(result.path("upcomingTasks").get(0).path("id").asLong()).isEqualTo(both);
        assertThat(result.path("upcomingTasks").get(1).path("priority").asText()).isEqualTo("URGENT");
        assertThat(result.path("todayReview").path("exists").asBoolean()).isTrue();
        assertThat(result.path("todayReview").path("summary").asText()).isEqualTo("😀".repeat(99)+"…");
        assertThat(result.path("latestNotifications").size()).isEqualTo(3);
        JsonNode empty=call(get("/api/dashboard/summary"),null,user(),200);
        assertThat(empty.path("todayCompletionRate").asDouble()).isZero();
        assertThat(empty.path("todayReview").path("reviewId").isNull()).isTrue();
    }
    @Test void notificationPaginationReadAllDeletionAndAccessErrors()throws Exception {
        User u=user(),other=user();long id=task(u,Map.of("title","通知分页"));
        for(int i=0;i<13;i++)jdbc.update("INSERT INTO sys_notification (user_id,task_id,type,title,content,create_time) VALUES (?,?,'TASK_DONE',?,'完整正文','2030-04-15 00:00:00')",u.id(),id,"通知"+i);
        JsonNode first=call(get("/api/notifications?pageSize=10"),null,u,200);
        JsonNode second=call(get("/api/notifications?page=2&pageSize=10"),null,u,200);
        assertThat(first.path("records").size()).isEqualTo(10);
        assertThat(second.path("records").size()).isEqualTo(3);
        assertThat(first.path("records").get(9).path("id").asLong()).isGreaterThan(second.path("records").get(0).path("id").asLong());
        long notice=first.path("records").get(0).path("id").asLong();
        call(get("/api/notifications/"+notice),null,u,200);
        assertThat(call(get("/api/notifications/unread-count"),null,u,200).path("count").asInt()).isEqualTo(13);
        call(put("/api/notifications/"+notice+"/read"),null,other,403);
        call(get("/api/notifications/"+Long.MAX_VALUE),null,u,404);
        assertThat(call(put("/api/notifications/read-all"),null,other,200).path("updatedCount").asInt()).isZero();
        assertThat(call(put("/api/notifications/read-all"),null,u,200).path("updatedCount").asInt()).isEqualTo(13);
        assertThat(call(put("/api/notifications/read-all"),null,u,200).path("updatedCount").asInt()).isZero();
        assertThat(call(get("/api/notifications?isRead=false"),null,u,200).path("total").asInt()).isZero();
        call(delete("/api/tasks/"+id),null,u,200);
        JsonNode retained=call(get("/api/notifications/"+notice),null,u,200);
        assertThat(retained.path("taskId").isNull()).isTrue();
        assertThat(retained.path("content").asText()).isEqualTo("完整正文");
        for(String query:List.of("page=0","pageSize=51","page=2147483648","isRead=invalid"))
            call(get("/api/notifications?"+query),null,u,400);
        call(get("/api/notifications"),null,null,401);
        call(get("/api/dashboard/summary"),null,null,401);
    }
}
