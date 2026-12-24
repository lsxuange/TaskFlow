package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.security.JwtUtil;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Value("${taskflow.jwt.secret}")
    private String jwtSecret;

    private final List<Long> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanCreatedUsers() {
        for (Long userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM sys_user WHERE id = ?", userId);
        }
        createdUserIds.clear();
    }

    private JsonNode request(
            MockHttpServletRequestBuilder builder, Object body, String token, int expectedStatus) throws Exception {
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON);
            if (body instanceof String raw) {
                builder.content(raw);
            } else {
                builder.content(objectMapper.writeValueAsBytes(body));
            }
        }
        MvcResult result = mockMvc.perform(builder).andExpect(status().is(expectedStatus)).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private String uniqueUsername() {
        return "tft" + UUID.randomUUID().toString().replace("-", "").substring(0, 9);
    }

    private Map<String, Object> registerPayload(String username, String password, String nickname) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", username);
        payload.put("password", password);
        if (nickname != null) {
            payload.put("nickname", nickname);
        }
        return payload;
    }

    private JsonNode register(String username, String password, String nickname) throws Exception {
        JsonNode response = request(
                post("/api/auth/register"),
                registerPayload(username, password, nickname),
                null,
                200);
        JsonNode data = response.path("data");
        if (data.has("id")) {
            createdUserIds.add(data.path("id").asLong());
        }
        return data;
    }

    private JsonNode loginResponse(String username, String password, int expectedStatus) throws Exception {
        return request(
                post("/api/auth/login"),
                Map.of("username", username, "password", password),
                null,
                expectedStatus);
    }

    private String loginToken(String username, String password) throws Exception {
        return loginResponse(username, password, 200).path("data").path("token").asText();
    }

    @Test
    void a1_registerValidationDuplicateAndDefaultData() throws Exception {
        String username = uniqueUsername();
        String password = "Pass1234";

        request(post("/api/auth/register"), Map.of("username", "abc", "password", password), null, 400);
        request(post("/api/auth/register"), Map.of("username", "bad-name", "password", password), null, 400);
        request(post("/api/auth/register"), Map.of("username", username, "password", "12345"), null, 400);
        request(post("/api/auth/register"), Map.of("username", username, "password", "a".repeat(21)), null, 400);
        request(post("/api/auth/register"),
                Map.of("username", username, "password", password, "nickname", "昵".repeat(51)), null, 400);
        request(post("/api/auth/register"), "{bad json", null, 400);

        JsonNode data = register(username, password, "测试昵称");
        long userId = data.path("id").asLong();
        assertThat(data.path("username").asText()).isEqualTo(username);
        assertThat(data.path("nickname").asText()).isEqualTo("测试昵称");
        assertThat(data.path("role").asText()).isEqualTo("USER");
        assertThat(data.has("password")).isFalse();

        Map<String, Object> userRow = jdbcTemplate.queryForMap(
                "SELECT role, status, password FROM sys_user WHERE id = ?", userId);
        String hash = (String) userRow.get("password");
        assertThat(userRow.get("role")).isEqualTo("USER");
        assertThat(((Number) userRow.get("status")).intValue()).isEqualTo(1);
        assertThat(hash).startsWith("$2").doesNotContain(password);
        assertThat(passwordEncoder.matches(password, hash)).isTrue();

        Map<String, Object> settingRow = jdbcTemplate.queryForMap(
                "SELECT reminder_enabled, today_reminder_enabled, due_soon_reminder_enabled, "
                        + "overdue_reminder_enabled, default_task_view FROM user_setting WHERE user_id = ?",
                userId);
        assertThat(settingRow.get("reminder_enabled")).isEqualTo(1);
        assertThat(settingRow.get("today_reminder_enabled")).isEqualTo(1);
        assertThat(settingRow.get("due_soon_reminder_enabled")).isEqualTo(1);
        assertThat(settingRow.get("overdue_reminder_enabled")).isEqualTo(1);
        assertThat(settingRow.get("default_task_view")).isEqualTo("LIST");

        List<String> categories = jdbcTemplate.queryForList(
                "SELECT CONCAT(name, ':', color, ':', sort_order) FROM task_category "
                        + "WHERE user_id = ? ORDER BY sort_order, id",
                String.class, userId);
        assertThat(categories).containsExactly("学习:#4F7CFF:1", "工作:#FF8A3D:2", "生活:#34C77B:3");

        JsonNode duplicate = request(
                post("/api/auth/register"), registerPayload(username, password, null), null, 409);
        assertThat(duplicate.path("code").asInt()).isEqualTo(409);
        JsonNode caseDuplicate = request(
                post("/api/auth/register"),
                registerPayload(username.toUpperCase(), password, null),
                null,
                409);
        assertThat(caseDuplicate.path("code").asInt()).isEqualTo(409);

        String noNicknameUsername = uniqueUsername();
        JsonNode noNickname = register(noNicknameUsername, password, null);
        assertThat(noNickname.path("nickname").asText()).isEqualTo(noNicknameUsername);
    }

    @Test
    void a2_loginValidationDisabledAccountAndTokenRejection() throws Exception {
        String username = uniqueUsername();
        String password = "Pass1234";
        JsonNode registered = register(username, password, "登录用户");
        long userId = registered.path("id").asLong();

        JsonNode wrongPassword = loginResponse(username, "Wrong123", 401);
        assertThat(wrongPassword.path("code").asInt()).isEqualTo(401);
        assertThat(wrongPassword.path("message").asText()).isEqualTo("用户名或密码错误");

        JsonNode missingUser = loginResponse(uniqueUsername(), password, 401);
        assertThat(missingUser.path("code").asInt()).isEqualTo(401);

        request(post("/api/auth/login"), Map.of("username", username), null, 400);

        JsonNode loginData = loginResponse(username, password, 200).path("data");
        String token = loginData.path("token").asText();
        assertThat(token.split("\\.")).hasSize(3);
        JsonNode user = loginData.path("user");
        assertThat(user.path("id").asLong()).isEqualTo(userId);
        assertThat(user.path("username").asText()).isEqualTo(username);
        assertThat(user.path("nickname").asText()).isEqualTo("登录用户");
        assertThat(user.path("role").asText()).isEqualTo("USER");
        assertThat(user.has("avatar")).isTrue();
        assertThat(user.path("avatar").isNull()).isTrue();
        assertThat(user.has("password")).isFalse();

        jdbcTemplate.update("UPDATE sys_user SET status = 0 WHERE id = ?", userId);
        JsonNode disabledExistingToken = request(get("/api/users/me"), null, token, 401);
        assertThat(disabledExistingToken.path("code").asInt()).isEqualTo(401);
        assertThat(disabledExistingToken.path("message").asText()).contains("禁用");

        JsonNode disabledLogin = loginResponse(username, password, 403);
        assertThat(disabledLogin.path("code").asInt()).isEqualTo(403);
        assertThat(disabledLogin.path("message").asText()).contains("禁用");
    }

    @Test
    void a3_logoutRequiresTokenAndReturnsUnifiedResponse() throws Exception {
        JsonNode anonymous = request(post("/api/auth/logout"), null, null, 401);
        assertThat(anonymous.path("code").asInt()).isEqualTo(401);

        String username = uniqueUsername();
        String password = "Pass1234";
        register(username, password, "退出用户");
        String token = loginToken(username, password);

        JsonNode logout = request(post("/api/auth/logout"), null, token, 200);
        assertThat(logout.path("code").asInt()).isEqualTo(200);
        assertThat(logout.has("data")).isTrue();
        assertThat(logout.path("data").isNull()).isTrue();

        request(get("/api/users/me"), null, token, 200);
    }

    @Test
    void a4_getCurrentUserProfile() throws Exception {
        JsonNode anonymous = request(get("/api/users/me"), null, null, 401);
        assertThat(anonymous.path("code").asInt()).isEqualTo(401);
        assertThat(anonymous.has("data")).isTrue();
        assertThat(anonymous.path("data").isNull()).isTrue();

        JsonNode invalid = request(get("/api/users/me"), null, "abc.def.ghi", 401);
        assertThat(invalid.path("code").asInt()).isEqualTo(401);

        String username = uniqueUsername();
        register(username, "Pass1234", "资料用户");
        String token = loginToken(username, "Pass1234");
        JsonNode profile = request(get("/api/users/me"), null, token, 200).path("data");

        assertThat(profile.path("username").asText()).isEqualTo(username);
        assertThat(profile.path("nickname").asText()).isEqualTo("资料用户");
        assertThat(profile.path("role").asText()).isEqualTo("USER");
        assertThat(profile.path("status").asInt()).isEqualTo(1);
        assertThat(profile.path("avatar").isNull()).isTrue();
        assertThat(profile.path("createTime").asText())
                .matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}");
        assertThat(profile.has("password")).isFalse();
    }

    @Test
    void a5_updateProfilePartialAndValidation() throws Exception {
        String username = uniqueUsername();
        register(username, "Pass1234", "旧昵称");
        String token = loginToken(username, "Pass1234");

        JsonNode nicknameUpdated = request(
                patch("/api/users/me"), Map.of("nickname", "新昵称"), token, 200).path("data");
        assertThat(nicknameUpdated.path("nickname").asText()).isEqualTo("新昵称");
        assertThat(nicknameUpdated.path("avatar").isNull()).isTrue();

        JsonNode avatarUpdated = request(
                patch("/api/users/me"), Map.of("avatar", "/static/avatars/avatar-1.png"), token, 200)
                .path("data");
        assertThat(avatarUpdated.path("nickname").asText()).isEqualTo("新昵称");
        assertThat(avatarUpdated.path("avatar").asText()).isEqualTo("/static/avatars/avatar-1.png");

        JsonNode avatarCleared = request(
                patch("/api/users/me"), "{\"avatar\":null}", token, 200).path("data");
        assertThat(avatarCleared.path("nickname").asText()).isEqualTo("新昵称");
        assertThat(avatarCleared.path("avatar").isNull()).isTrue();
        JsonNode persisted = request(get("/api/users/me"), null, token, 200).path("data");
        assertThat(persisted.path("avatar").isNull()).isTrue();

        JsonNode unchanged = request(patch("/api/users/me"), "{}", token, 200).path("data");
        assertThat(unchanged.path("nickname").asText()).isEqualTo("新昵称");

        request(patch("/api/users/me"), "{\"nickname\":null}", token, 400);
        request(patch("/api/users/me"), Map.of("nickname", "   "), token, 400);
        request(patch("/api/users/me"), Map.of("nickname", "昵".repeat(51)), token, 400);
        request(patch("/api/users/me"), Map.of("avatar", "https://example.com/a.png"), token, 400);
        request(patch("/api/users/me"), Map.of("avatar", "/static/../secret.png"), token, 400);
        request(patch("/api/users/me"),
                Map.of("avatar", "/static/avatars/" + "a".repeat(250) + ".png"), token, 400);
        request(patch("/api/users/me"), Map.of("nickname", "匿名修改"), null, 401);
    }

    @Test
    void a6_changePasswordValidationAndRelogin() throws Exception {
        String username = uniqueUsername();
        String oldPassword = "Pass1234";
        String newPassword = "NewPass5678";
        long userId = register(username, oldPassword, "改密用户").path("id").asLong();
        String token = loginToken(username, oldPassword);

        JsonNode wrongOld = request(
                put("/api/users/me/password"),
                Map.of("oldPassword", "Wrong123", "newPassword", newPassword),
                token,
                400);
        assertThat(wrongOld.path("code").asInt()).isEqualTo(400);
        assertThat(wrongOld.path("message").asText()).isEqualTo("旧密码错误");

        request(put("/api/users/me/password"),
                Map.of("oldPassword", oldPassword, "newPassword", oldPassword), token, 400);
        request(put("/api/users/me/password"),
                Map.of("oldPassword", oldPassword, "newPassword", "12345"), token, 400);
        request(put("/api/users/me/password"), Map.of("oldPassword", oldPassword), token, 400);
        request(put("/api/users/me/password"),
                Map.of("oldPassword", oldPassword, "newPassword", newPassword), null, 401);

        JsonNode changed = request(
                put("/api/users/me/password"),
                Map.of("oldPassword", oldPassword, "newPassword", newPassword),
                token,
                200);
        assertThat(changed.path("code").asInt()).isEqualTo(200);
        assertThat(changed.has("data")).isTrue();
        assertThat(changed.path("data").isNull()).isTrue();

        String newHash = jdbcTemplate.queryForObject(
                "SELECT password FROM sys_user WHERE id = ?", String.class, userId);
        assertThat(passwordEncoder.matches(newPassword, newHash)).isTrue();
        assertThat(passwordEncoder.matches(oldPassword, newHash)).isFalse();

        loginResponse(username, oldPassword, 401);
        String newToken = loginToken(username, newPassword);
        assertThat(newToken).isNotBlank();

        // 决议 #3：不维护服务端 Token 黑名单，改密前签发的 Token 仍可访问
        request(get("/api/users/me"), null, token, 200);
    }

    @Test
    void jwtInvalidExpiredUnknownUserAndAdminRules() throws Exception {
        String username = uniqueUsername();
        long userId = register(username, "Pass1234", "权限用户").path("id").asLong();
        String token = loginToken(username, "Pass1234");

        JsonNode forbidden = request(get("/api/admin/users"), null, token, 403);
        assertThat(forbidden.path("code").asInt()).isEqualTo(403);

        String[] parts = token.split("\\.");
        String signature = parts[2];
        int mid = signature.length() / 2;
        char replacement = signature.charAt(mid) == 'A' ? 'B' : 'A';
        parts[2] = signature.substring(0, mid) + replacement + signature.substring(mid + 1);
        request(get("/api/users/me"), null, String.join(".", parts), 401);

        JwtUtil shortLivedJwt = new JwtUtil(jwtSecret, 1);
        String expiredToken = shortLivedJwt.generateToken(userId, "USER");
        Thread.sleep(1200L);
        request(get("/api/users/me"), null, expiredToken, 401);

        JwtUtil normalJwt = new JwtUtil(jwtSecret, 3600);
        request(get("/api/users/me"), null, normalJwt.generateToken(99999999L, "USER"), 401);

        request(get("/api/health"), null, null, 401);

        jdbcTemplate.update("UPDATE sys_user SET role = 'ADMIN' WHERE id = ?", userId);
        String adminToken = loginToken(username, "Pass1234");
        MvcResult adminResult = mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andReturn();
        assertThat(adminResult.getResponse().getStatus()).isNotIn(401, 403);
    }

    @Test
    void corsPreflightAndErrorResponseHeaders() throws Exception {
        String origin = "http://localhost:5174";
        MvcResult preflight = mockMvc.perform(options("/api/auth/login")
                        .header("Origin", origin)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,authorization"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(preflight.getResponse().getHeader("Access-Control-Allow-Origin")).isEqualTo(origin);
        assertThat(preflight.getResponse().getHeader("Access-Control-Allow-Methods"))
                .contains("PATCH", "DELETE");
        assertThat(preflight.getResponse().getHeader("Access-Control-Allow-Headers")).isNotBlank();

        MvcResult unauthorized = mockMvc.perform(get("/api/users/me").header("Origin", origin))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(unauthorized.getResponse().getHeader("Access-Control-Allow-Origin")).isEqualTo(origin);
    }
}
