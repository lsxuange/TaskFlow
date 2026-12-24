package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Cross-module delivery checks against the real database; every fixture is owned by this test. */
@SpringBootTest @AutoConfigureMockMvc
class Batch8JourneyIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    long userId;
    String token;
    String today;

    JsonNode call(MockHttpServletRequestBuilder request, Object body, int code) throws Exception {
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        var response = mvc.perform(request).andExpect(status().is(code)).andReturn().getResponse();
        var root = json.readTree(response.getContentAsByteArray());
        assertThat(root.path("code").asInt()).isEqualTo(code);
        return root.path("data");
    }
    @BeforeEach void setup() throws Exception {
        String name = "tf8" + UUID.randomUUID().toString().replace("-", "").substring(0,12);
        userId = call(post("/api/auth/register"), Map.of("username", name, "password", "test123"), 200).path("id").asLong();
        token = call(post("/api/auth/login"), Map.of("username", name, "password", "test123"), 200).path("token").asText();
        today = LocalDate.now(clock).toString();
    }
    @AfterEach void cleanup() {
        if (userId != 0) jdbc.update("DELETE FROM sys_user WHERE id=?", userId);
    }
    @Test void taskScheduleCompletionNotificationReviewAndStatisticsJourney() throws Exception {
        long category = call(post("/api/categories"), Map.of("name", "交付回归", "color", "#4F7CFF", "sortOrder", -1), 200).path("id").asLong();
        long task = call(post("/api/tasks"), Map.of("title", "批次八业务闭环", "categoryId", category, "description", "保留描述"), 200).path("id").asLong();
        assertThat(call(get("/api/schedule/unscheduled"), null, 200).path("total").asInt()).isEqualTo(1);
        call(patch("/api/tasks/"+task+"/plan-date"), Map.of("planDate", today), 200);
        assertThat(call(get("/api/schedule/unscheduled"), null, 200).path("total").asInt()).isZero();
        assertThat(call(get("/api/schedule/day").param("date", today), null, 200).toString()).contains("批次八业务闭环");
        assertThat(call(get("/api/notifications"), null, 200).path("total").asInt()).isEqualTo(1);
        call(patch("/api/tasks/"+task+"/status"), Map.of("status", "IN_PROGRESS"), 200);
        var done = call(patch("/api/tasks/"+task+"/status"), Map.of("status", "DONE"), 200);
        assertThat(done.path("completeTime").isTextual()).isTrue();
        call(patch("/api/tasks/"+task+"/status"), Map.of("status", "DONE"), 200);
        assertThat(call(get("/api/tasks/"+task+"/status-logs"), null, 200).size()).isEqualTo(3);
        assertThat(call(get("/api/notifications"), null, 200).path("total").asInt()).isEqualTo(2);
        call(put("/api/notifications/read-all"), null, 200);
        assertThat(call(get("/api/notifications/unread-count"), null, 200).path("count").asInt()).isZero();
        long review = call(post("/api/reviews"), Map.of("reviewType", "TASK", "reviewDate", today, "title", "完成后的复盘", "taskId", task, "lessons", "先安排再执行"), 200).path("id").asLong();
        assertThat(call(get("/api/tasks/"+task+"/reviews"), null, 200).get(0).path("id").asLong()).isEqualTo(review);
        var stats = call(get("/api/statistics/overview"), null, 200);
        assertThat(stats.path("doneCount").asInt()).isEqualTo(1);
        assertThat(stats.path("completionRate").asDouble()).isEqualTo(100);
        assertThat(call(get("/api/statistics/reviews"), null, 200).path("taskCount").asInt()).isEqualTo(1);
        call(delete("/api/categories/"+category), null, 200);
        assertThat(call(get("/api/tasks/"+task), null, 200).path("categoryId").isNull()).isTrue();
        call(delete("/api/tasks/"+task), null, 200);
        assertThat(call(get("/api/reviews/"+review), null, 200).path("taskId").isNull()).isTrue();
        assertThat(call(get("/api/notifications"), null, 200).path("total").asInt()).isEqualTo(2);
    }
    @Test void dailyReviewConflictAndSettingsJourney() throws Exception {
        call(patch("/api/settings"), Map.of("defaultTaskView", "BOARD", "reminderEnabled", false), 200);
        var settings = call(get("/api/settings"), null, 200);
        assertThat(settings.path("defaultTaskView").asText()).isEqualTo("BOARD");
        long task = call(post("/api/tasks"), Map.of("title", "无提醒的今日计划", "planDate", today), 200).path("id").asLong();
        assertThat(call(get("/api/notifications"), null, 200).path("total").asInt()).isZero();
        call(patch("/api/tasks/"+task), Map.of("description", "局部更新"), 200);
        assertThat(call(get("/api/tasks/"+task), null, 200).path("planDate").asText()).isEqualTo(today);
        var body = Map.of("reviewType", "DAILY", "reviewDate", today, "achievements", "完成计划", "lessons", "每天及时复盘");
        long review = call(post("/api/reviews"), body, 200).path("id").asLong();
        call(post("/api/reviews"), body, 409);
        assertThat(call(get("/api/reviews/daily").param("date", today), null, 200).path("id").asLong()).isEqualTo(review);
        assertThat(call(get("/api/dashboard/summary"), null, 200).path("todayReview").path("summary").asText()).isEqualTo("每天及时复盘");
        assertThat(call(get("/api/reviews/daily/related-tasks").param("date", today), null, 200).toString()).contains("无提醒的今日计划");
        assertThat(call(get("/api/statistics/reviews"), null, 200).path("dailyCount").asInt()).isEqualTo(1);
        call(delete("/api/reviews/"+review), null, 200);
        assertThat(call(get("/api/reviews/daily").param("date", today), null, 200).isNull()).isTrue();
    }
}
