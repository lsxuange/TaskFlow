package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TaskControllerIntegrationTest.FixedTime.class)
class TaskControllerIntegrationTest {
    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean @Primary Clock fixedClock() {
            return Clock.fixed(Instant.parse("2030-04-15T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
        }
    }

    private record User(long id, String token) {}
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    private final List<Long> users = new ArrayList<>();

    @AfterEach
    void cleanup() {
        users.forEach(id -> jdbc.update("DELETE FROM sys_user WHERE id=?", id));
    }

    private JsonNode call(MockHttpServletRequestBuilder request, Object body, User user, int expected) throws Exception {
        if (user != null) request.header("Authorization", "Bearer " + user.token());
        if (body != null) request.contentType(MediaType.APPLICATION_JSON)
                .content(body instanceof String raw ? raw : json.writeValueAsString(body));
        var response = mvc.perform(request).andExpect(status().is(expected)).andReturn().getResponse();
        JsonNode result = json.readTree(response.getContentAsByteArray());
        assertThat(result.path("code").asInt()).isEqualTo(expected);
        return result.path("data");
    }

    private User user() throws Exception {
        String name = "tf2" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        var data = call(post("/api/auth/register"), Map.of("username", name, "password", "test123"), null, 200);
        long id = data.path("id").asLong();
        users.add(id);
        var login = call(post("/api/auth/login"), Map.of("username", name, "password", "test123"), null, 200);
        return new User(id, login.path("token").asText());
    }

    private long task(User user, String body) throws Exception {
        return call(post("/api/tasks"), body, user, 200).path("id").asLong();
    }

    private JsonNode state(User user, long id, String status) throws Exception {
        return call(patch("/api/tasks/" + id + "/status"), Map.of("status", status), user, 200);
    }

    private long count(String table, long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE task_id=?", Long.class, id);
    }

    @Test
    void createEditExecuteCompleteRollbackAndCompleteAgain() throws Exception {
        User u = user();
        long id = task(u, "{\"title\":\"原任务\",\"description\":\"保留描述\",\"attentionNotes\":\"单独注意\",\"deadline\":\"2030-04-20\"}");
        JsonNode created = call(get("/api/tasks/" + id), null, u, 200);
        assertThat(created.path("status").asText()).isEqualTo("TODO");
        assertThat(created.path("priority").asText()).isEqualTo("MEDIUM");
        assertThat(created.path("completeTime").isNull()).isTrue();
        assertThat(created.has("userId")).isFalse();
        JsonNode edited = call(patch("/api/tasks/" + id), "{\"title\":\"修改任务\",\"attentionNotes\":null}", u, 200);
        assertThat(edited.path("description").asText()).isEqualTo("保留描述");
        assertThat(edited.path("attentionNotes").isNull()).isTrue();
        assertThat(state(u, id, "IN_PROGRESS").path("completeTime").isNull()).isTrue();
        JsonNode done = state(u, id, "DONE");
        assertThat(done.path("completeTime").asText()).isEqualTo("2030-04-15 10:00:00");
        assertThat(count("task_status_log", id)).isEqualTo(3);
        assertThat(count("sys_notification", id)).isEqualTo(1);
        assertThat(state(u, id, "DONE").path("completeTime")).isEqualTo(done.path("completeTime"));
        assertThat(count("task_status_log", id)).isEqualTo(3);
        assertThat(count("sys_notification", id)).isEqualTo(1);
        assertThat(state(u, id, "IN_PROGRESS").path("completeTime").isNull()).isTrue();
        state(u, id, "DONE");
        assertThat(count("sys_notification", id)).isEqualTo(2);
        state(u, id, "TODO");
        JsonNode persisted = call(get("/api/tasks/" + id), null, u, 200);
        assertThat(persisted.path("status").asText()).isEqualTo("TODO");
        assertThat(persisted.path("completeTime").isNull()).isTrue();
        var logs = call(get("/api/tasks/" + id + "/status-logs"), null, u, 200);
        assertThat(logs.size()).isEqualTo(6);
        assertThat(logs.get(0).path("toStatus").asText()).isEqualTo("TODO");
        assertThat(logs.get(5).path("fromStatus").isNull()).isTrue();
        for (int i = 1; i < logs.size(); i++)
            assertThat(logs.get(i - 1).path("id").asLong()).isGreaterThan(logs.get(i).path("id").asLong());
    }

    @Test
    void concurrentCompletionIsExactlyOneEvent() throws Exception {
        User u = user(); long id = task(u, "{\"title\":\"并发完成\"}");
        var executor = Executors.newFixedThreadPool(4);
        try {
            var work = new ArrayList<Callable<JsonNode>>();
            for (int i = 0; i < 8; i++) work.add(() -> state(u, id, "DONE"));
            for (var result : executor.invokeAll(work))
                assertThat(result.get().path("status").asText()).isEqualTo("DONE");
        } finally { executor.shutdownNow(); }
        assertThat(count("task_status_log", id)).isEqualTo(2);
        assertThat(count("sys_notification", id)).isEqualTo(1);
    }

    @Test
    void patchValidatesMergedDatesAndRejectsWrongTypes() throws Exception {
        User u = user();
        long id = task(u, "{\"title\":\"日期规则\",\"planDate\":\"2030-04-16\",\"deadline\":\"2030-04-20\",\"reminderDate\":\"2030-04-18\"}");
        for (String body : List.of("{\"title\":null}", "{\"title\":\"  \"}", "{\"status\":\"DONE\"}",
                "{\"priority\":null}", "{\"priority\":\"UNKNOWN\"}", "{\"categoryId\":1.2}",
                "{\"planDate\":\"2030-02-30\"}", "{\"planDate\":\"2030-04-21\"}",
                "{\"deadline\":\"2030-04-17\"}", "{\"reminderDate\":\"2030-04-14\"}",
                "{\"reminderDate\":\"2030-04-21\"}", "{\"description\":123}"))
            call(patch("/api/tasks/" + id), body, u, 400);
        for (String field : List.of("description", "attentionNotes")) {
            call(patch("/api/tasks/" + id), Map.of(field, "字".repeat(2001)), u, 400);
            call(patch("/api/tasks/" + id), Map.of(field, "字".repeat(2000)), u, 200);
        }
        call(post("/api/tasks"), "{}", u, 400);
        call(post("/api/tasks"), "{\"title\":\"新建不能传状态\",\"status\":\"TODO\"}", u, 400);
        call(patch("/api/tasks/" + id + "/status"), Map.of("status", "INVALID"), u, 400);
        call(patch("/api/tasks/" + id + "/priority"), "{}", u, 400);
        JsonNode cleared = call(patch("/api/tasks/" + id), "{\"planDate\":null,\"deadline\":null,\"reminderDate\":null}", u, 200);
        assertThat(cleared.path("deadline").isNull()).isTrue();
    }

    @Test
    void preservesHistoricalReminderUnlessChangedToAnotherPastDate() throws Exception {
        User u = user(); long id = task(u, "{\"title\":\"历史日期\"}");
        jdbc.update("UPDATE task SET reminder_date='2030-04-10' WHERE id=?", id);
        assertThat(call(patch("/api/tasks/" + id), Map.of("title", "保留历史"), u, 200)
                .path("reminderDate").asText()).isEqualTo("2030-04-10");
        call(patch("/api/tasks/" + id), Map.of("reminderDate", "2030-04-10"), u, 200);
        call(patch("/api/tasks/" + id), Map.of("reminderDate", "2030-04-11"), u, 400);
    }

    @Test
    void isolatesTaskAndCategoryDataAndReturns403Or404() throws Exception {
        User owner = user(), other = user(); long id = task(owner, "{\"title\":\"私有任务\"}");
        long category = call(get("/api/categories"), null, owner, 200).get(0).path("id").asLong();
        for (String suffix : List.of("", "/status-logs")) call(get("/api/tasks/" + id + suffix), null, other, 403);
        call(patch("/api/tasks/" + id), Map.of("title", "越权"), other, 403);
        call(patch("/api/tasks/" + id + "/status"), Map.of("status", "DONE"), other, 403);
        call(patch("/api/tasks/" + id + "/priority"), Map.of("priority", "LOW"), other, 403);
        call(delete("/api/tasks/" + id), null, other, 403);
        call(patch("/api/categories/" + category), Map.of("name", "越权"), other, 403);
        call(delete("/api/categories/" + category), null, other, 403);
        call(post("/api/tasks"), Map.of("title", "错误引用", "categoryId", category), other, 400);
        assertThat(call(get("/api/tasks"), null, other, 200).path("total").asLong()).isZero();
        call(get("/api/tasks/9223372036854775807"), null, owner, 404);
        call(get("/api/tasks"), null, null, 401);
    }

    @Test
    void categoryCrudUniquenessSortingCountAndDeleteSetNull() throws Exception {
        User u = user();
        long id = call(post("/api/categories"), Map.of("name", "Focus", "color", "#112233", "sortOrder", -10), u, 200).path("id").asLong();
        call(post("/api/categories"), Map.of("name", "focus"), u, 409);
        long task = task(u, "{\"title\":\"分类任务\",\"categoryId\":" + id + "}");
        state(u, task, "DONE");
        var categories = call(get("/api/categories"), null, u, 200);
        assertThat(categories.get(0).path("id").asLong()).isEqualTo(id);
        assertThat(categories.get(0).path("taskCount").asLong()).isEqualTo(1);
        var edited = call(patch("/api/categories/" + id), "{\"color\":null}", u, 200);
        assertThat(edited.path("name").asText()).isEqualTo("Focus");
        assertThat(edited.path("color").isNull()).isTrue();
        call(patch("/api/categories/" + id), Map.of("name", "学习"), u, 409);
        call(patch("/api/categories/" + id), "{\"name\":null}", u, 400);
        call(patch("/api/categories/" + id), Map.of("sortOrder", "1"), u, 400);
        call(delete("/api/categories/" + id), null, u, 200);
        assertThat(call(get("/api/tasks/" + task), null, u, 200).path("categoryId").isNull()).isTrue();
    }

    @Test
    void reminderSyncCancelsRestoresAndNeverResendsSentKeys() throws Exception {
        User u = user();
        long id = task(u, "{\"title\":\"提醒同步\",\"planDate\":\"2030-04-16\",\"deadline\":\"2030-04-18\",\"reminderDate\":\"2030-04-17\"}");
        assertThat(count("task_reminder", id)).isEqualTo(4);
        long todayId = jdbc.queryForObject("SELECT id FROM task_reminder WHERE task_id=? AND reminder_type='TODAY'", Long.class, id);
        call(patch("/api/tasks/" + id), Map.of("planDate", "2030-04-17"), u, 200);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE id=?", String.class, todayId)).isEqualTo("CANCELLED");
        call(patch("/api/tasks/" + id), Map.of("planDate", "2030-04-16"), u, 200);
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE id=?", String.class, todayId)).isEqualTo("PENDING");
        jdbc.update("UPDATE task_reminder SET status='SENT' WHERE id=?", todayId);
        state(u, id, "DONE");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder WHERE task_id=? AND status='PENDING'", Long.class, id)).isZero();
        state(u, id, "TODO");
        assertThat(jdbc.queryForObject("SELECT status FROM task_reminder WHERE id=?", String.class, todayId)).isEqualTo("SENT");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder WHERE task_id=? AND status='PENDING'", Long.class, id)).isEqualTo(3);
        long before = count("task_reminder", id);
        call(patch("/api/tasks/" + id + "/priority"), Map.of("priority", "URGENT"), u, 200);
        assertThat(count("task_reminder", id)).isEqualTo(before);
        assertThat(count("task_status_log", id)).isEqualTo(3);
    }

    @Test
    void pastRemindersAreNotRestoredAndDisabledSettingsCancelPending() throws Exception {
        User u = user(); long id = task(u, "{\"title\":\"过期提醒\",\"deadline\":\"2030-04-10\"}");
        jdbc.update("INSERT INTO task_reminder (task_id,user_id,reminder_type,target_date,remind_date,status) "
                + "VALUES (?,?,'TODAY','2030-04-10','2030-04-10','CANCELLED')", id, u.id());
        state(u, id, "DONE"); state(u, id, "TODO");
        var rows = jdbc.queryForList("SELECT reminder_type,status FROM task_reminder WHERE task_id=? ORDER BY reminder_type", id);
        assertThat(rows.get(0).get("status")).isEqualTo("SENT");
        assertThat(rows.get(1).get("status")).isEqualTo("CANCELLED");
        jdbc.update("UPDATE user_setting SET reminder_enabled=0 WHERE user_id=?", u.id());
        call(patch("/api/tasks/" + id), Map.of("title", "关闭提醒"), u, 200);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_reminder WHERE task_id=? AND status='PENDING'", Long.class, id)).isZero();
        state(u, id, "DONE");
        assertThat(count("sys_notification", id)).isEqualTo(3);
    }

    @Test
    void listPaginationOrderingFiltersAndBoardCountsFollowContract() throws Exception {
        User u = user();
        long urgent = task(u, "{\"title\":\"alpha 100%\",\"priority\":\"URGENT\",\"deadline\":\"2030-04-20\"}");
        task(u, "{\"title\":\"alpha other\",\"priority\":\"LOW\"}");
        long high = task(u, "{\"title\":\"beta\",\"priority\":\"HIGH\",\"planDate\":\"2030-04-15\"}");
        state(u, high, "DONE");
        var first = call(get("/api/tasks").param("pageSize", "1"), null, u, 200);
        assertThat(first.path("total").asLong()).isEqualTo(3);
        assertThat(first.path("records").get(0).path("id").asLong()).isEqualTo(urgent);
        assertThat(call(get("/api/tasks").param("pageSize", "1").param("page", "2"), null, u, 200)
                .path("records").get(0).path("id").asLong()).isEqualTo(high);
        assertThat(call(get("/api/tasks").param("keyword", "%"), null, u, 200).path("total").asLong()).isEqualTo(1);
        assertThat(call(get("/api/tasks").param("status", "DONE"), null, u, 200).path("total").asLong()).isEqualTo(1);
        assertThat(call(get("/api/tasks").param("dateField", "plan").param("startDate", "2030-04-15")
                .param("endDate", "2030-04-15"), null, u, 200).path("total").asLong()).isEqualTo(1);
        var board = call(get("/api/tasks/board").param("status", "DONE").param("limit", "1"), null, u, 200);
        assertThat(board.path("counts").path("TODO").asInt()).isEqualTo(2);
        assertThat(board.path("TODO").size()).isEqualTo(1);
        assertThat(board.path("counts").path("DONE").asInt()).isEqualTo(1);
        for (var entry : Map.of("page", "0", "pageSize", "51", "priority", "BAD", "status", "BAD", "startDate", "2030-04-15").entrySet())
            call(get("/api/tasks").param(entry.getKey(), entry.getValue()), null, u, 400);
        call(get("/api/tasks/board").param("limit", "201"), null, u, 400);
    }

    @Test
    void deletingTaskCascadesHistoryRemindersAndPreservesNotificationReview() throws Exception {
        User u = user(); long id = task(u, "{\"title\":\"删除关联\",\"deadline\":\"2030-04-20\"}");
        state(u, id, "DONE");
        jdbc.update("INSERT INTO review (user_id,review_type,task_id,title,review_date) VALUES (?,'TASK',?,'保留复盘','2030-04-15')", u.id(), id);
        call(delete("/api/tasks/" + id), null, u, 200);
        assertThat(count("task_status_log", id)).isZero();
        assertThat(count("task_reminder", id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE user_id=? AND task_id IS NULL", Long.class, u.id())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM review WHERE user_id=? AND task_id IS NULL", Long.class, u.id())).isEqualTo(1);
        call(get("/api/tasks/" + id), null, u, 404);
    }
}
