package com.taskflow;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.*;
import com.taskflow.service.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest @AutoConfigureMockMvc
class Batch6IntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired ReminderDispatchService dispatch;
    record User(long id,String token) {}
    List<Long> users=new ArrayList<>();
    @AfterEach void cleanup(){users.forEach(id->jdbc.update("DELETE FROM sys_user WHERE id=?",id));}
    JsonNode call(MockHttpServletRequestBuilder req,Object body,User user,int code)throws Exception {
        if(user!=null)req.header("Authorization","Bearer "+user.token());
        if(body!=null)req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        var response=mvc.perform(req).andExpect(status().is(code)).andReturn().getResponse();
        var root=json.readTree(response.getContentAsByteArray());assertThat(root.path("code").asInt()).isEqualTo(code);return root.path("data");
    }
    User user()throws Exception {
        String name="tf6"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        long id=call(post("/api/auth/register"),Map.of("username",name,"password","test123"),null,200).path("id").asLong();users.add(id);
        return new User(id,call(post("/api/auth/login"),Map.of("username",name,"password","test123"),null,200).path("token").asText());
    }
    long task(User u)throws Exception {return call(post("/api/tasks"),Map.of("title","batch6 task"),u,200).path("id").asLong();}
    StatisticsService at(String date) { return new StatisticsService(jdbc,Clock.fixed(LocalDate.parse(date).atStartOfDay(ZoneId.of("Asia/Shanghai")).toInstant(),ZoneId.of("Asia/Shanghai"))); }
    JsonNode tree(Object value) {return json.valueToTree(value);}

    @Test void allSixEndpointsRequireAuthenticationAndEmptyStatisticsAreComplete()throws Exception {
        User u=user();
        for(String path:List.of("/statistics/overview","/statistics/task-trend","/statistics/priority-distribution","/statistics/reviews","/settings")) call(get("/api"+path),null,null,401);
        call(patch("/api/settings"),Map.of(),null,401);
        var overview=call(get("/api/statistics/overview"),null,u,200);
        assertThat(overview.path("totalCount").asLong()).isZero();assertThat(overview.path("completionRate").asDouble()).isZero();
        var trend=call(get("/api/statistics/task-trend"),null,u,200);assertThat(trend.size()).isEqualTo(7);
        var priorities=call(get("/api/statistics/priority-distribution"),null,u,200);assertThat(priorities.size()).isEqualTo(4);
        assertThat(priorities.findValuesAsText("priority")).containsExactly("URGENT","HIGH","MEDIUM","LOW");
        priorities.forEach(item->assertThat(item.path("count").asLong()).isZero());
        var reviews=call(get("/api/statistics/reviews"),null,u,200);assertThat(reviews.path("dateDistribution").size()).isEqualTo(30);assertThat(reviews.path("recentReviews").size()).isZero();
        call(get("/api/statistics/task-trend?dimension=YEAR"),null,u,400);
    }
    @Test void overviewRoundsAndUsesCurrentStatusDeadlineAndOwner()throws Exception {
        User u=user(),other=user();long done=task(u),todo=task(u),progress=task(u),foreign=task(other);
        jdbc.update("UPDATE task SET status='DONE',deadline='2030-01-01',priority='URGENT' WHERE id=?",done);
        jdbc.update("UPDATE task SET deadline='2030-04-14',priority='LOW' WHERE id=?",todo);
        jdbc.update("UPDATE task SET status='IN_PROGRESS',deadline='2030-04-15',priority='HIGH' WHERE id=?",progress);
        jdbc.update("UPDATE task SET deadline='2030-01-01',status='DONE' WHERE id=?",foreign);
        var v=tree(at("2030-04-15").overview(u.id));
        assertThat(v.path("totalCount").asInt()).isEqualTo(3);assertThat(v.path("doneCount").asInt()).isEqualTo(1);
        assertThat(v.path("todoCount").asInt()).isEqualTo(1);assertThat(v.path("inProgressCount").asInt()).isEqualTo(1);
        assertThat(v.path("overdueCount").asInt()).isEqualTo(1);assertThat(v.path("completionRate").asDouble()).isEqualTo(33.3);
        var p=tree(at("2030-04-15").priorities(u.id));assertThat(p.get(0).path("count").asInt()).isEqualTo(1);assertThat(p.get(2).path("count").asInt()).isZero();
    }
    @Test void trendUsesShanghaiMidnightAndIsoWeekYearWithZeroBuckets()throws Exception {
        User u=user(),other=user();long first=task(u),last=task(u),outside=task(u),foreign=task(other);
        jdbc.update("UPDATE task SET complete_time='2020-12-29 00:00:00' WHERE id=?",first);
        jdbc.update("UPDATE task SET complete_time='2021-01-04 23:59:59' WHERE id=?",last);
        jdbc.update("UPDATE task SET complete_time='2021-01-05 00:00:00' WHERE id=?",outside);
        jdbc.update("UPDATE task SET complete_time='2021-01-04 12:00:00' WHERE id=?",foreign);
        var day=tree(at("2021-01-04").trend(u.id,"day"));assertThat(day.size()).isEqualTo(7);
        assertThat(day.get(0).path("completedCount").asInt()).isEqualTo(1);assertThat(day.get(1).path("completedCount").asInt()).isZero();assertThat(day.get(6).path("completedCount").asInt()).isEqualTo(1);
        var week=tree(at("2021-01-04").trend(u.id,"week"));assertThat(week.size()).isEqualTo(8);
        assertThat(week.get(6).path("period").asText()).isEqualTo("2020-W53");assertThat(week.get(7).path("period").asText()).isEqualTo("2021-W01");
        assertThat(week.get(7).path("startDate").asText()).isEqualTo("2021-01-04");assertThat(week.get(7).path("endDate").asText()).isEqualTo("2021-01-10");
        var month=tree(at("2021-01-04").trend(u.id,"month"));assertThat(month.size()).isEqualTo(6);assertThat(month.get(0).path("period").asText()).isEqualTo("2020-08");assertThat(month.get(4).path("completedCount").asInt()).isEqualTo(1);assertThat(month.get(5).path("completedCount").asInt()).isEqualTo(2);
    }
    @Test void reviewDistributionCountsOnlyDailyAndRecentUsesSharedSummaryAndStableOrder()throws Exception {
        User u=user(),other=user();
        for(String date:List.of("2030-03-16","2030-03-17","2030-04-15","2030-04-16")) call(post("/api/reviews"),Map.of("reviewType","DAILY","reviewDate",date),u,200);
        call(post("/api/reviews"),Map.of("reviewType","DAILY","reviewDate","2030-04-15"),other,200);
        long last=0;
        for(int i=0;i<6;i++) last=call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate","2030-04-15","title","item"+i,"lessons","😀".repeat(101)),u,200).path("id").asLong();
        jdbc.update("UPDATE review SET create_time='2030-04-15 12:00:00' WHERE user_id=? AND review_type='TASK'",u.id);
        var r=tree(at("2030-04-15").reviews(u.id));assertThat(r.path("totalCount").asInt()).isEqualTo(10);assertThat(r.path("dailyCount").asInt()).isEqualTo(4);assertThat(r.path("taskCount").asInt()).isEqualTo(6);
        var distribution=r.path("dateDistribution");assertThat(distribution.size()).isEqualTo(30);assertThat(distribution.get(0).path("date").asText()).isEqualTo("2030-03-17");assertThat(distribution.get(0).path("count").asInt()).isEqualTo(1);assertThat(distribution.get(29).path("count").asInt()).isEqualTo(1);
        var recent=r.path("recentReviews");assertThat(recent.size()).isEqualTo(5);assertThat(recent.get(0).path("reviewDate").asText()).isEqualTo("2030-04-16");assertThat(recent.get(1).path("id").asLong()).isEqualTo(last);assertThat(recent.get(1).path("summary").asText()).isEqualTo("😀".repeat(99)+"…");
    }
    @Test void settingsStrictPatchPreservesFieldsAndUserIsolation()throws Exception {
        User u=user(),other=user();var initial=call(get("/api/settings"),null,u,200);
        assertThat(initial.size()).isEqualTo(5);assertThat(initial.path("reminderEnabled").isBoolean()).isTrue();assertThat(initial.path("defaultTaskView").asText()).isEqualTo("LIST");
        assertThat(call(patch("/api/settings"),Map.of(),u,200)).isEqualTo(initial);
        var changed=call(patch("/api/settings"),Map.of("defaultTaskView","BOARD","todayReminderEnabled",false),u,200);
        assertThat(changed.path("todayReminderEnabled").asBoolean()).isFalse();assertThat(changed.path("dueSoonReminderEnabled").asBoolean()).isTrue();
        assertThat(call(get("/api/settings"),null,u,200)).isEqualTo(changed);assertThat(call(get("/api/settings"),null,other,200)).isEqualTo(initial);
        String username=jdbc.queryForObject("SELECT username FROM sys_user WHERE id=?",String.class,u.id);
        var relogged=new User(u.id,call(post("/api/auth/login"),Map.of("username",username,"password","test123"),null,200).path("token").asText());
        assertThat(call(get("/api/settings"),null,relogged,200)).isEqualTo(changed);
        for(String body:List.of("{\"userId\":1}","{\"reminderEnabled\":null}","{\"reminderEnabled\":1}","{\"defaultTaskView\":\"board\"}","{\"defaultTaskView\":null}","[]","{\"todayReminderEnabled\":\"false\"}")) call(patch("/api/settings"),json.readTree(body),u,400);
        assertThat(call(get("/api/settings"),null,u,200)).isEqualTo(changed);
    }
    void reminder(User u,long task,String type,String state) {
        jdbc.update("INSERT INTO task_reminder(task_id,user_id,reminder_type,target_date,remind_date,status) VALUES(?,?,?,CURRENT_DATE(),CURRENT_DATE(),?)",task,u.id,type,state);
    }
    @Test void disablingCancelsOnlyPendingMatchingTypesAndEnablingNeverRestores()throws Exception {
        User u=user(),other=user();long t=task(u),f=task(other);
        for(String type:List.of("TODAY","DUE_SOON","OVERDUE","CUSTOM")) reminder(u,t,type,"PENDING");reminder(other,f,"TODAY","PENDING");
        call(patch("/api/settings"),Map.of("todayReminderEnabled",false),u,200);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=? AND reminder_type='TODAY'",String.class,t)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder WHERE task_id=? AND status='PENDING'",Integer.class,t)).isEqualTo(3);
        jdbc.update("UPDATE task_reminder SET status='SENT' WHERE task_id=? AND reminder_type='DUE_SOON'",t);
        call(patch("/api/settings"),Map.of("reminderEnabled",false),u,200);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder WHERE task_id=? AND status='CANCELLED'",Integer.class,t)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=? AND reminder_type='DUE_SOON'",String.class,t)).isEqualTo("SENT");
        call(patch("/api/settings"),Map.of("reminderEnabled",true,"todayReminderEnabled",true),u,200);
        dispatch.dispatch(t);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE user_id=?",Integer.class,u.id)).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=?",String.class,f)).isEqualTo("PENDING");
    }
    @Test void concurrentSettingsChangesAndTaskSavesDoNotLoseFieldsOrRecreateDisabledReminders()throws Exception {
        User u=user();long t=task(u);var pool=Executors.newFixedThreadPool(3);var gate=new CountDownLatch(1);
        try {
            var a=pool.submit(()->{gate.await();call(patch("/api/settings"),Map.of("reminderEnabled",false),u,200);return true;});
            var b=pool.submit(()->{gate.await();call(patch("/api/settings"),Map.of("defaultTaskView","BOARD"),u,200);return true;});
            var c=pool.submit(()->{gate.await();call(patch("/api/tasks/"+t+"/plan-date"),Map.of("planDate",LocalDate.now(ZoneId.of("Asia/Shanghai")).toString()),u,200);dispatch.dispatch(t);return true;});
            gate.countDown();assertThat(a.get(20,TimeUnit.SECONDS)).isTrue();assertThat(b.get(20,TimeUnit.SECONDS)).isTrue();assertThat(c.get(20,TimeUnit.SECONDS)).isTrue();
        } finally {pool.shutdownNow();}
        var s=call(get("/api/settings"),null,u,200);assertThat(s.path("reminderEnabled").asBoolean()).isFalse();assertThat(s.path("defaultTaskView").asText()).isEqualTo("BOARD");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder WHERE user_id=? AND status='PENDING'",Integer.class,u.id)).isZero();
        // A task-completion event remains independent of date-reminder settings.
        call(patch("/api/tasks/"+t+"/status"),Map.of("status","DONE"),u,200);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE user_id=? AND type='TASK_DONE'",Integer.class,u.id)).isEqualTo(1);
    }
}
