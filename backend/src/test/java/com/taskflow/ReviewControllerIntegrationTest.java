package com.taskflow;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.*;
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
class ReviewControllerIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    record User(long id,String token) {}
    List<Long> users=new ArrayList<>();
    @AfterEach void cleanup(){users.forEach(id->jdbc.update("DELETE FROM sys_user WHERE id=?",id));}
    JsonNode call(MockHttpServletRequestBuilder req,Object body,User user,int code)throws Exception{
        if(user!=null)req.header("Authorization","Bearer "+user.token());
        if(body!=null)req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        var response=mvc.perform(req).andExpect(status().is(code)).andReturn().getResponse();
        var root=json.readTree(response.getContentAsByteArray());assertThat(root.path("code").asInt()).isEqualTo(code);return root.path("data");
    }
    User user()throws Exception{
        String name="tf5"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        long id=call(post("/api/auth/register"),Map.of("username",name,"password","test123"),null,200).path("id").asLong();users.add(id);
        return new User(id,call(post("/api/auth/login"),Map.of("username",name,"password","test123"),null,200).path("token").asText());
    }
    JsonNode daily(User u,String day)throws Exception{return call(post("/api/reviews"),Map.of("reviewType","DAILY","reviewDate",day,"lessons","收获"),u,200);}
    long task(User u,String title)throws Exception{return call(post("/api/tasks"),Map.of("title",title),u,200).path("id").asLong();}
    @Test void dailyCrudPatchAndConflict()throws Exception{
        User u=user();
        assertThat(call(get("/api/reviews/daily?date=2030-04-15"),null,u,200).isNull()).isTrue();
        var first=daily(u,"2030-04-15");long id=first.path("id").asLong();
        call(post("/api/reviews"),Map.of("reviewType","DAILY","reviewDate","2030-04-15"),u,409);
        daily(u,"2030-04-16");
        call(patch("/api/reviews/"+id),Map.of("reviewDate","2030-04-16"),u,409);
        var update=call(patch("/api/reviews/"+id),Map.of("achievements","完成"),u,200);
        assertThat(update.path("lessons").asText()).isEqualTo("收获");
        var clear=new HashMap<String,Object>();clear.put("lessons",null);
        assertThat(call(patch("/api/reviews/"+id),clear,u,200).path("summary").asText()).isEqualTo("完成");
        call(patch("/api/reviews/"+id),Map.of("reviewType","TASK"),u,400);
        clear.clear();clear.put("reviewDate",null);call(patch("/api/reviews/"+id),clear,u,400);
        call(delete("/api/reviews/"+id),null,u,200);call(get("/api/reviews/"+id),null,u,404);
        daily(u,"2030-04-15");
    }
    @Test void typeConstraintsLengthsAndBadInputs()throws Exception{
        User u=user();long t=task(u,"本人的任务");
        for(var extra:List.of(Map.of("taskId",(Object)t),Map.of("background",(Object)"背景"),Map.of("targetResult",(Object)"目标"))){
            var body=new HashMap<String,Object>(extra);body.put("reviewType","DAILY");body.put("reviewDate","2030-04-15");call(post("/api/reviews"),body,u,400);
        }
        call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate","2030-04-15"),u,400);
        call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate","2030-04-15","title"," "),u,400);
        for(String field:List.of("background","targetResult","actualResult","achievements","lessons","problems","improvementPlan")){
            var body=new HashMap<String,Object>(Map.of("reviewType","TASK","reviewDate","2030-04-15","title","边界"));body.put(field,"文".repeat(2000));
            call(post("/api/reviews"),body,u,200);body.put(field,"文".repeat(2001));call(post("/api/reviews"),body,u,400);
        }
        call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate","2030-04-15","title","长".repeat(201)),u,400);
        for(String date:List.of("2030-02-30","2030-4-15","0999-01-01"))call(get("/api/reviews/daily").param("date",date),null,u,400);
        call(get("/api/reviews?startDate=2030-04-16&endDate=2030-04-15"),null,u,400);
        call(get("/api/reviews?reviewType=OTHER"),null,u,400);call(get("/api/reviews?pageSize=51"),null,u,400);
        call(post("/api/reviews"),Map.of("reviewType","DAILY","reviewDate","2030-04-15","unknown",true),u,400);
    }
    @Test void privacyAndTaskDeletionRetainsReview()throws Exception{
        User u=user(),other=user();long own=task(u,"关联任务"),foreign=task(other,"他人任务");
        for(long id:List.of(foreign,Long.MAX_VALUE))call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate","2030-04-15","title","事件","taskId",id),u,400);
        long id=call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate","2030-04-15","title","事件","taskId",own),u,200).path("id").asLong();
        call(get("/api/reviews/"+id),null,other,403);call(patch("/api/reviews/"+id),Map.of(),other,403);call(delete("/api/reviews/"+id),null,other,403);
        assertThat(call(get("/api/reviews"),null,other,200).path("total").asInt()).isZero();
        assertThat(call(get("/api/tasks/"+own+"/reviews"),null,u,200).get(0).path("id").asLong()).isEqualTo(id);
        call(delete("/api/tasks/"+own),null,u,200);
        var retained=call(get("/api/reviews/"+id),null,u,200);assertThat(retained.path("taskId").isNull()).isTrue();assertThat(retained.path("taskTitle").isNull()).isTrue();
        call(get("/api/reviews"),null,null,401);call(get("/api/reviews/9223372036854775807"),null,u,404);
    }
    @Test void filteringOrderingSearchAndSharedUnicodeSummary()throws Exception{
        User u=user();daily(u,"2030-04-15");
        long task=task(u,"任务");String text="😀".repeat(101);
        long id=call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate","2030-04-16","title","100%_检索","lessons",text,"achievements","次选","taskId",task),u,200).path("id").asLong();
        var page=call(get("/api/reviews?pageSize=1"),null,u,200);assertThat(page.path("total").asInt()).isEqualTo(2);assertThat(page.path("records").get(0).path("id").asLong()).isEqualTo(id);
        assertThat(call(get("/api/reviews?page=2&pageSize=1"),null,u,200).path("records").get(0).path("reviewType").asText()).isEqualTo("DAILY");
        assertThat(call(get("/api/reviews").param("keyword","%_"),null,u,200).path("total").asInt()).isEqualTo(1);
        assertThat(call(get("/api/reviews?reviewType=DAILY&startDate=2030-04-15&endDate=2030-04-15"),null,u,200).path("total").asInt()).isEqualTo(1);
        String summary="😀".repeat(99)+"…";
        assertThat(page.path("records").get(0).path("summary").asText()).isEqualTo(summary);
        assertThat(call(get("/api/tasks/"+task+"/reviews"),null,u,200).get(0).path("summary").asText()).isEqualTo(summary);
        long empty=call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate","2030-04-16","title","空内容"),u,200).path("id").asLong();
        assertThat(call(get("/api/reviews/"+empty),null,u,200).path("summary").isNull()).isTrue();
    }
    @Test void relatedTasksUseDateBoundariesAndCurrentState()throws Exception{
        User u=user(),other=user();long start=task(u,"开始"),before=task(u,"前一天"),end=task(u,"下一天"),unfinished=task(u,"未完成"),foreign=task(other,"外部");
        for(long id:List.of(start,foreign))jdbc.update("UPDATE task SET plan_date='2030-04-15',status='DONE',complete_time='2030-04-15 00:00:00',create_time='2030-04-15 00:00:00' WHERE id=?",id);
        jdbc.update("UPDATE task SET complete_time='2030-04-14 23:59:59',create_time='2030-04-14 23:59:59' WHERE id=?",before);
        jdbc.update("UPDATE task SET complete_time='2030-04-16 00:00:00',create_time='2030-04-16 00:00:00' WHERE id=?",end);
        jdbc.update("UPDATE task SET plan_date='2030-04-15',create_time='2030-04-15 23:59:59' WHERE id=?",unfinished);
        var result=call(get("/api/reviews/daily/related-tasks?date=2030-04-15"),null,u,200);
        assertThat(result.path("planned").size()).isEqualTo(2);assertThat(result.path("unfinished").size()).isEqualTo(1);
        assertThat(result.path("completed").size()).isEqualTo(1);assertThat(result.path("completed").get(0).path("id").asLong()).isEqualTo(start);
        assertThat(result.path("createdToday").size()).isEqualTo(2);
    }
    @Test void concurrentDailyCreationHasOneWinner()throws Exception{
        User u=user();var gate=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try{
            Callable<Integer> create=()->{gate.await();return mvc.perform(post("/api/reviews").header("Authorization","Bearer "+u.token()).contentType(MediaType.APPLICATION_JSON).content("{\"reviewType\":\"DAILY\",\"reviewDate\":\"2030-04-15\"}")).andReturn().getResponse().getStatus();};
            var a=pool.submit(create);var b=pool.submit(create);gate.countDown();assertThat(List.of(a.get(15,TimeUnit.SECONDS),b.get(15,TimeUnit.SECONDS))).containsExactlyInAnyOrder(200,409);
        }finally{pool.shutdownNow();}
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM review WHERE user_id=?",Long.class,u.id())).isEqualTo(1L);
    }
    @Test void taskReviewCanChangeAndClearAssociationAndRequiresTitleAfterMerge()throws Exception{
        User u=user();long a=task(u,"任务 A"),b=task(u,"任务 B");
        long id=call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate","2030-04-15","title","事件","taskId",a),u,200).path("id").asLong();
        assertThat(call(patch("/api/reviews/"+id),Map.of("taskId",b),u,200).path("taskTitle").asText()).isEqualTo("任务 B");
        var body=new HashMap<String,Object>();body.put("taskId",null);
        assertThat(call(patch("/api/reviews/"+id),body,u,200).path("taskId").isNull()).isTrue();
        body.clear();body.put("title",null);call(patch("/api/reviews/"+id),body,u,400);
        call(patch("/api/reviews/"+id),Map.of("reviewType","TASK","title","新标题"),u,200);
        assertThat(call(get("/api/tasks/"+b+"/reviews"),null,u,200).size()).isZero();
    }
    @Test void dailyPatchChecksMergedFieldsAndStableOrderAndDashboardSummary()throws Exception{
        User u=user();String today=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai")).toString();
        long id=daily(u,today).path("id").asLong();
        for(String field:List.of("background","targetResult"))call(patch("/api/reviews/"+id),Map.of(field,"非空"),u,400);
        var dashboard=call(get("/api/dashboard/summary"),null,u,200).path("todayReview");
        assertThat(dashboard.path("reviewId").asLong()).isEqualTo(id);assertThat(dashboard.path("summary").asText()).isEqualTo("收获");
        long second=call(post("/api/reviews"),Map.of("reviewType","TASK","reviewDate",today,"title","同日事项"),u,200).path("id").asLong();
        jdbc.update("UPDATE review SET create_time='2026-01-01 00:00:00' WHERE user_id=?",u.id());
        var records=call(get("/api/reviews"),null,u,200).path("records");
        assertThat(records.get(0).path("id").asLong()).isEqualTo(second);
        assertThat(records.get(1).path("id").asLong()).isEqualTo(id);
    }
}
