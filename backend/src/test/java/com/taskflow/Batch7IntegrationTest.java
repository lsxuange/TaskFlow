package com.taskflow;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.*;
import com.taskflow.service.ReminderDispatchService;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest @AutoConfigureMockMvc
class Batch7IntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired ReminderDispatchService dispatch;
    record User(long id, String name, String token) {}
    final List<Long> users = new ArrayList<>();
    @AfterEach void cleanup() { users.forEach(id -> jdbc.update("DELETE FROM sys_user WHERE id=?", id)); }
    JsonNode call(MockHttpServletRequestBuilder request, Object body, User actor, int code) throws Exception {
        if (actor != null) request.header("Authorization", "Bearer " + actor.token());
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        var response = mvc.perform(request).andExpect(status().is(code)).andReturn().getResponse();
        var root = json.readTree(response.getContentAsByteArray());
        assertThat(root.path("code").asInt()).isEqualTo(code);
        return root.path("data");
    }
    User user(boolean admin) throws Exception {
        String name = "tf7" + UUID.randomUUID().toString().replace("-", "").substring(0,12);
        long id = call(post("/api/auth/register"), Map.of("username",name,"password","test123"),null,200).path("id").asLong();
        users.add(id);
        if (admin) jdbc.update("UPDATE sys_user SET role='ADMIN' WHERE id=?",id);
        String token = call(post("/api/auth/login"),Map.of("username",name,"password","test123"),null,200).path("token").asText();
        return new User(id,name,token);
    }
    void publicUser(JsonNode user) {
        var names = new HashSet<String>(); user.fieldNames().forEachRemaining(names::add);
        assertThat(names).containsExactlyInAnyOrder("id","username","nickname","avatar","role","status","createTime");
    }
    @Test void allFourEndpointsEnforceAuthenticationAndAdminRole() throws Exception {
        User regular = user(false), admin = user(true);
        for (User actor : Arrays.asList(null, regular)) {
            int code = actor == null ? 401 : 403;
            for (String path : List.of("/users","/users/"+regular.id(),"/statistics")) call(get("/api/admin"+path),null,actor,code);
            call(patch("/api/admin/users/"+regular.id()+"/status"),Map.of("status",0),actor,code);
        }
        publicUser(call(get("/api/admin/users/"+regular.id()),null,admin,200));
        call(get("/api/admin/statistics"),null,admin,200);
    }
    @Test void listFiltersBothFieldsPaginatesAndOrdersByTimeThenId() throws Exception {
        User admin=user(true), first=user(false), second=user(false);
        String marker=UUID.randomUUID().toString();
        for(User u:List.of(first,second)) jdbc.update("UPDATE sys_user SET nickname=?,create_time='2026-01-01 12:00:00' WHERE id=?",marker,u.id());
        jdbc.update("UPDATE sys_user SET status=0 WHERE id=?",first.id());
        var one=call(get("/api/admin/users").param("keyword",marker).param("pageSize","1"),null,admin,200);
        assertThat(one.path("total").asInt()).isEqualTo(2);assertThat(one.path("page").asInt()).isEqualTo(1);
        assertThat(one.path("records").get(0).path("id").asLong()).isEqualTo(second.id()); publicUser(one.path("records").get(0));
        var two=call(get("/api/admin/users").param("keyword",marker).param("pageSize","1").param("page","2"),null,admin,200);
        assertThat(two.path("records").get(0).path("id").asLong()).isEqualTo(first.id());
        var disabled=call(get("/api/admin/users").param("keyword",marker).param("status","0"),null,admin,200);
        assertThat(disabled.path("total").asInt()).isEqualTo(1);
        var byName=call(get("/api/admin/users").param("keyword",second.name()),null,admin,200);
        assertThat(byName.path("records").get(0).path("id").asLong()).isEqualTo(second.id());
        assertThat(call(get("/api/admin/users").param("keyword",marker).param("page","99"),null,admin,200).path("records").isEmpty()).isTrue();
        assertThat(call(get("/api/admin/users").param("keyword",marker+"%"),null,admin,200).path("total").asInt()).isZero();
        var defaults=call(get("/api/admin/users"),null,admin,200);
        assertThat(defaults.path("pageSize").asInt()).isEqualTo(10);
    }
    @Test void invalidQueriesBodiesAndMissingUsersReturnContractErrors() throws Exception {
        User admin=user(true), target=user(false);
        for(String query:List.of("page=0","page=-1","page=no","page=2147483648","pageSize=0","pageSize=51","pageSize=1.5","status=2","status=","status=false"))
            call(get("/api/admin/users?"+query),null,admin,400);
        String path="/api/admin/users/"+target.id()+"/status";
        for(String body:List.of("{}","[]","null","{\"status\":null}","{\"status\":\"0\"}","{\"status\":true}","{\"status\":0.0}","{\"status\":2}","{\"status\":-1}","{\"status\":0,\"role\":\"ADMIN\"}"))
            call(patch(path),json.readTree(body),admin,400);
        assertThat(call(get("/api/admin/users/"+target.id()),null,admin,200).path("status").asInt()).isEqualTo(1);
        call(get("/api/admin/users/9223372036854775807"),null,admin,404);
        call(patch("/api/admin/users/9223372036854775807/status"),Map.of("status",0),admin,404);
    }
    @Test void selfProtectionOtherAdminAndIdempotence() throws Exception {
        User admin=user(true), other=user(true);
        call(patch("/api/admin/users/"+admin.id()+"/status"),Map.of("status",0),admin,400);
        call(patch("/api/admin/users/"+admin.id()+"/status"),Map.of("status",1),admin,200);
        String path="/api/admin/users/"+other.id()+"/status";
        var disabled=call(patch(path),Map.of("status",0),admin,200);publicUser(disabled);
        assertThat(disabled.path("role").asText()).isEqualTo("ADMIN");
        assertThat(call(patch(path),Map.of("status",0),admin,200)).isEqualTo(disabled);
        call(get("/api/admin/statistics"),null,other,401);
        call(patch(path),Map.of("status",1),admin,200);
        call(get("/api/admin/statistics"),null,other,200);
    }
    @Test void disableImmediatelyRejectsOldTokenAndLoginAndPreservesPendingReminders() throws Exception {
        User admin=user(true), target=user(false);
        long task=call(post("/api/tasks"),Map.of("title","batch7 reminder"),target,200).path("id").asLong();
        jdbc.update("INSERT INTO task_reminder(task_id,user_id,reminder_type,target_date,remind_date,status) VALUES(?,?,'OVERDUE',CURRENT_DATE(),CURRENT_DATE(),'PENDING')",task,target.id());
        String path="/api/admin/users/"+target.id()+"/status";
        call(patch(path),Map.of("status",0),admin,200);
        call(get("/api/users/me"),null,target,401);
        call(post("/api/auth/login"),Map.of("username",target.name(),"password","test123"),null,403);
        dispatch.dispatch(task);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=?",String.class,task)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE user_id=?",Long.class,target.id())).isZero();
        call(patch(path),Map.of("status",1),admin,200);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=?",String.class,task)).isEqualTo("PENDING");
        dispatch.dispatch(task);dispatch.dispatch(task);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=?",String.class,task)).isEqualTo("SENT");
        call(post("/api/auth/login"),Map.of("username",target.name(),"password","test123"),null,200);
        call(get("/api/tasks/"+task),null,target,200);
    }
    @Test void platformStatisticsIncludesDisabledOwnersAndAllRecordTypes() throws Exception {
        User admin=user(true), target=user(false);
        call(post("/api/tasks"),Map.of("title","platform task"),target,200);
        call(post("/api/reviews"),Map.of("reviewType","TASK","title","platform review","reviewDate","2026-12-22"),target,200);
        call(patch("/api/admin/users/"+target.id()+"/status"),Map.of("status",0),admin,200);
        var stats=call(get("/api/admin/statistics"),null,admin,200);
        assertThat(stats.size()).isEqualTo(5);
        assertThat(stats.path("userTotal").asLong()).isEqualTo(jdbc.queryForObject("SELECT COUNT(*) FROM sys_user",Long.class));
        assertThat(stats.path("userEnabledCount").asLong()).isEqualTo(jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE status=1",Long.class));
        assertThat(stats.path("userDisabledCount").asLong()).isEqualTo(jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE status=0",Long.class));
        assertThat(stats.path("taskTotalCount").asLong()).isEqualTo(jdbc.queryForObject("SELECT COUNT(*) FROM task",Long.class));
        assertThat(stats.path("reviewTotalCount").asLong()).isEqualTo(jdbc.queryForObject("SELECT COUNT(*) FROM review",Long.class));
    }
}
