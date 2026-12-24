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
@Import(ScheduleControllerIntegrationTest.FixedTime.class)
class ScheduleControllerIntegrationTest {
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
    @AfterEach void cleanup() { users.forEach(id -> jdbc.update("DELETE FROM sys_user WHERE id=?", id)); }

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
        String name = "tf3" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        long id = call(post("/api/auth/register"), Map.of("username", name, "password", "test123"), null, 200).path("id").asLong();
        users.add(id);
        return new User(id, call(post("/api/auth/login"), Map.of("username", name, "password", "test123"), null, 200).path("token").asText());
    }
    private long task(User u, String body) throws Exception {
        return call(post("/api/tasks"), body, u, 200).path("id").asLong();
    }
    private JsonNode get(String path, User u) throws Exception { return call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path), null, u, 200); }
    private JsonNode plan(User u, long id, String body, int code) throws Exception {
        return call(patch("/api/tasks/" + id + "/plan-date"), body, u, code);
    }
    private String reminder(long id, String date) {
        return jdbc.queryForObject("SELECT status FROM task_reminder WHERE task_id=? AND reminder_type='TODAY' AND target_date=?",
                String.class, id, date);
    }

    @Test void monthWeekDayUsePlanDateAndCurrentStatusWithUserIsolation() throws Exception {
        User u = user(), other = user();
        long first = task(u, "{\"title\":\"月末\",\"planDate\":\"2030-12-31\",\"priority\":\"LOW\"}");
        long high = task(u, "{\"title\":\"高优先级\",\"planDate\":\"2030-12-31\",\"priority\":\"HIGH\"}");
        task(u, "{\"title\":\"次年\",\"planDate\":\"2031-01-01\"}");
        task(u, "{\"title\":\"范围外\",\"planDate\":\"2031-01-06\"}");
        task(u, "{\"title\":\"只有截止\",\"deadline\":\"2030-12-31\"}");
        task(other, "{\"title\":\"他人任务\",\"planDate\":\"2030-12-31\"}");
        call(patch("/api/tasks/" + first + "/status"), Map.of("status", "DONE"), u, 200);
        JsonNode month = get("/api/schedule/month?year=2030&month=12", u);
        assertThat(month.size()).isEqualTo(1);
        assertThat(month.get(0).path("date").asText()).isEqualTo("2030-12-31");
        assertThat(month.get(0).path("total").asInt()).isEqualTo(2);
        assertThat(month.get(0).path("completed").asInt()).isEqualTo(1);
        JsonNode week = get("/api/schedule/week?startDate=2030-12-30", u);
        assertThat(week.size()).isEqualTo(2);
        assertThat(week.get(1).path("date").asText()).isEqualTo("2031-01-01");
        JsonNode day = get("/api/schedule/day?date=2030-12-31", u);
        assertThat(day.path("total").asInt()).isEqualTo(2);
        assertThat(day.path("tasks").get(0).path("id").asLong()).isEqualTo(high);
        call(patch("/api/tasks/" + first + "/status"), Map.of("status", "TODO"), u, 200);
        assertThat(get("/api/schedule/day?date=2030-12-31", u).path("completed").asInt()).isZero();
        assertThat(get("/api/schedule/month?year=2030&month=12", u).get(0).path("completed").asInt()).isZero();
        assertThat(get("/api/schedule/week?startDate=2030-12-30", u).get(0).path("completed").asInt()).isZero();
    }

    @Test void leapDayEmptyPeriodsAndUntruncatedDay() throws Exception {
        User u = user();
        assertThat(get("/api/schedule/month?year=2032&month=2", u).size()).isZero();
        assertThat(get("/api/schedule/week?startDate=2032-02-27", u).size()).isZero();
        assertThat(get("/api/schedule/day?date=2032-02-29", u).path("total").asInt()).isZero();
        for (int i = 0; i < 52; i++) task(u, "{\"title\":\"任务" + i + "\",\"planDate\":\"2032-02-29\"}");
        JsonNode day = get("/api/schedule/day?date=2032-02-29", u);
        assertThat(day.path("total").asInt()).isEqualTo(52);
        assertThat(day.path("tasks").size()).isEqualTo(52);
        assertThat(get("/api/schedule/month?year=2032&month=2", u).get(0).path("total").asInt()).isEqualTo(52);
        assertThat(get("/api/schedule/week?startDate=2032-02-27", u).get(0).path("total").asInt()).isEqualTo(52);
    }

    @Test void unscheduledPaginationStatusAndDefaultOrdering() throws Exception {
        User u = user(), other = user();
        long low = task(u, "{\"title\":\"低\",\"priority\":\"LOW\"}");
        long noDeadline = task(u, "{\"title\":\"高无截止\",\"priority\":\"HIGH\"}");
        long early = task(u, "{\"title\":\"高早截止\",\"priority\":\"HIGH\",\"deadline\":\"2030-05-01\"}");
        long later = task(u, "{\"title\":\"高晚截止\",\"priority\":\"HIGH\",\"deadline\":\"2030-05-02\"}");
        task(u, "{\"title\":\"已安排\",\"planDate\":\"2030-04-15\"}");
        task(other, "{\"title\":\"他人未安排\"}");
        call(patch("/api/tasks/" + low + "/status"), Map.of("status", "DONE"), u, 200);
        JsonNode page = get("/api/schedule/unscheduled?page=1&pageSize=2", u);
        assertThat(page.path("total").asInt()).isEqualTo(4);
        assertThat(page.path("records").get(0).path("id").asLong()).isEqualTo(early);
        assertThat(page.path("records").get(1).path("id").asLong()).isEqualTo(later);
        assertThat(get("/api/schedule/unscheduled?page=2&pageSize=2", u).path("records").get(0).path("id").asLong()).isEqualTo(noDeadline);
        assertThat(get("/api/schedule/unscheduled?status=DONE", u).path("total").asInt()).isEqualTo(1);
        assertThat(get("/api/schedule/unscheduled", u).path("pageSize").asInt()).isEqualTo(10);
        assertThat(get("/api/schedule/unscheduled?page=9", u).path("records").size()).isZero();
    }

    @Test void invalidQueryAndUnauthenticatedRequestsReturnClientErrors() throws Exception {
        User u = user();
        for (String path : List.of("month", "month?year=2030", "month?year=999&month=1", "month?year=2030&month=13",
                "month?year=x&month=2", "month?year=2030&month=0", "week", "week?startDate=2030-02-29",
                "week?startDate=9999-12-27", "day", "day?date=2030-4-15", "day?date=0001-01-01",
                "unscheduled?page=0", "unscheduled?pageSize=51", "unscheduled?status=BAD", "unscheduled?page=x"))
            call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/schedule/" + path), null, u, 400);
        for (String path : List.of("month?year=2030&month=4", "week?startDate=2030-04-15", "day?date=2030-04-15", "unscheduled"))
            call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/schedule/" + path), null, null, 401);
    }

    @Test void planDateSyncsRemindersAndDispatchesDueNotificationsAfterCommit() throws Exception {
        User u = user();
        long id = task(u, "{\"title\":\"改期\",\"deadline\":\"2030-04-30\",\"reminderDate\":\"2030-04-15\"}");
        // A reminder that was valid when created must remain valid when only the plan date changes.
        jdbc.update("UPDATE task SET reminder_date='2030-04-01' WHERE id=?", id);
        plan(u, id, "{\"planDate\":\"2030-04-15\"}", 200);
        assertThat(reminder(id, "2030-04-15")).isEqualTo("SENT");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE task_id=? AND type='TODAY_TASK'", Long.class, id)).isEqualTo(1);
        plan(u, id, "{\"planDate\":\"2030-04-16\"}", 200);
        assertThat(reminder(id, "2030-04-15")).isEqualTo("SENT");
        assertThat(reminder(id, "2030-04-16")).isEqualTo("PENDING");
        jdbc.update("UPDATE task_reminder SET status='SENT' WHERE task_id=? AND reminder_type='TODAY' AND target_date='2030-04-16'", id);
        plan(u, id, "{\"planDate\":null}", 200);
        plan(u, id, "{\"planDate\":\"2030-04-16\"}", 200);
        assertThat(reminder(id, "2030-04-16")).isEqualTo("SENT");
        plan(u, id, "{\"planDate\":\"2030-04-15\"}", 200);
        assertThat(reminder(id, "2030-04-15")).isEqualTo("SENT");
        plan(u, id, "{\"planDate\":\"2030-05-01\"}", 400);
        assertThat(get("/api/tasks/" + id, u).path("planDate").asText()).isEqualTo("2030-04-15");
        assertThat(get("/api/tasks/" + id, u).path("reminderDate").asText()).isEqualTo("2030-04-01");
        assertThat(reminder(id, "2030-04-15")).isEqualTo("SENT");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys_notification WHERE task_id=?", Long.class, id)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_status_log WHERE task_id=?", Long.class, id)).isEqualTo(1);
        call(patch("/api/tasks/" + id + "/status"), Map.of("status", "DONE"), u, 200);
        JsonNode completed = get("/api/tasks/" + id, u);
        plan(u, id, "{\"planDate\":\"2030-04-14\"}", 200);
        assertThat(get("/api/tasks/" + id, u).path("completeTime")).isEqualTo(completed.path("completeTime"));
        assertThat(reminder(id, "2030-04-15")).isEqualTo("SENT");
    }

    @Test void planDateValidationOwnershipAndRollbackOnSyncFailure() throws Exception {
        User u = user(), other = user();
        long id = task(u, "{\"title\":\"校验\"}");
        for (String body : List.of("{}", "[]", "null", "{\"planDate\":1}", "{\"planDate\":\"\"}",
                "{\"planDate\":\"2030-02-29\"}", "{\"planDate\":\"0999-01-01\"}",
                "{\"planDate\":null,\"title\":\"不允许\"}")) plan(u, id, body, 400);
        plan(other, id, "{\"planDate\":null}", 403);
        plan(u, Long.MAX_VALUE, "{\"planDate\":null}", 404);
        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/tasks/" + id + "/reviews"), null, other, 403);
        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/tasks/" + Long.MAX_VALUE + "/reviews"), null, u, 404);
        plan(null, id, "{\"planDate\":null}", 401);
        // Force the synchronization query to fail after UPDATE; the date must roll back.
        jdbc.update("DELETE FROM user_setting WHERE user_id=?", u.id());
        plan(u, id, "{\"planDate\":\"2030-04-15\"}", 500);
        assertThat(get("/api/tasks/" + id, u).path("planDate").isNull()).isTrue();
    }

    @Test void relatedReviewsUseOwnedTaskFilterOrderAndSharedSummary() throws Exception {
        User u = user(), other = user();
        long id = task(u, "{\"title\":\"关联任务\"}");
        assertThat(get("/api/tasks/" + id + "/reviews", u).size()).isZero();
        for (int i = 0; i < 3; i++) jdbc.update("INSERT INTO review(user_id,review_type,task_id,title,review_date,lessons,achievements,create_time) "
                + "VALUES (?,'TASK',?,?,'2030-04-15',?,?,'2030-04-15 10:00:00')", u.id(), id, "复盘" + i,
                i == 0 ? "经验优先" : i == 1 ? "😀".repeat(101) : "  ", i == 2 ? "成果回退" : "后备");
        // Even malformed cross-user/type associations must not leak through the projection.
        jdbc.update("INSERT INTO review(user_id,review_type,task_id,review_date) VALUES (?,'TASK',?,'2030-04-15')", other.id(), id);
        jdbc.update("INSERT INTO review(user_id,review_type,task_id,review_date) VALUES (?,'DAILY',?,'2030-04-15')", u.id(), id);
        JsonNode reviews = get("/api/tasks/" + id + "/reviews", u);
        assertThat(reviews.size()).isEqualTo(3);
        assertThat(reviews.get(0).path("title").asText()).isEqualTo("复盘2");
        assertThat(reviews.get(0).path("summary").asText()).isEqualTo("成果回退");
        assertThat(reviews.get(1).path("summary").asText()).isEqualTo("😀".repeat(99) + "…");
        assertThat(reviews.get(2).path("summary").asText()).isEqualTo("经验优先");
        assertThat(reviews.get(0).path("taskTitle").asText()).isEqualTo("关联任务");
        assertThat(com.taskflow.mapper.ReviewBriefMapper.summary(null, " ", "")).isNull();
        assertThat(com.taskflow.mapper.ReviewBriefMapper.summary("a".repeat(100))).hasSize(100);
        assertThat(com.taskflow.mapper.ReviewBriefMapper.summary(null, null, "实际", "问题")).isEqualTo("实际");
    }
}
