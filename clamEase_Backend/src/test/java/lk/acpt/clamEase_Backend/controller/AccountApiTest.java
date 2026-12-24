package lk.acpt.clamEase_Backend.controller;

import com.jayway.jsonpath.JsonPath;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountApiTest {

    private static final String TEMPORARY = "Temp@12345";
    private static final String NEW = "MyOwn@6789";
    private static final String PROTECTED = "/api/v1/policies";

    @Autowired MockMvc mvc;
    @Autowired UserRepo userRepo;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        clean();
        userRepo.save(User.builder().fullName("Officer").email("officer@test.lk")
                .passwordHash(new BCryptPasswordEncoder(4).encode(TEMPORARY)).mustChangePassword(true)
                .role(Role.OFFICER).status(UserStatus.ACTIVE).build());
    }

    @AfterEach
    void clean() {
        for (String table : List.of("audit_logs", "refresh_tokens", "users")) {
            jdbc.execute("delete from " + table);
        }
    }

    @Test
    void temporaryPasswordMustBeChangedBeforeAnythingElse() throws Exception {
        String session = login(TEMPORARY).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.mustChangePassword").value(true))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(session, "$.data.accessToken");
        callWith(token).andExpect(status().isForbidden());

        String changed = change(token, TEMPORARY, NEW).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.mustChangePassword").value(false))
                .andReturn().getResponse().getContentAsString();

        callWith(JsonPath.read(changed, "$.data.accessToken")).andExpect(status().isOk());
        refresh(JsonPath.read(session, "$.data.refreshToken")).andExpect(status().isUnauthorized());
        refresh(JsonPath.read(changed, "$.data.refreshToken")).andExpect(status().isOk());
        login(TEMPORARY).andExpect(status().isUnauthorized());
        login(NEW).andExpect(status().isOk());
    }

    @Test
    void changeIsAuditedWithoutThePassword() throws Exception {
        change(accessToken(), TEMPORARY, NEW).andExpect(status().isOk());

        assertThat(jdbc.queryForList("select * from audit_logs where action = 'CHANGE_PASSWORD'")).singleElement()
                .satisfies(row -> assertThat(row.toString()).doesNotContain(NEW).doesNotContain(TEMPORARY));
    }

    @Test
    void badPasswordsAreReportedOnTheField() throws Exception {
        String token = accessToken();
        change(token, "wrong", NEW).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currentPassword").isNotEmpty());
        change(token, TEMPORARY, "short").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").isNotEmpty());
        change(token, TEMPORARY, TEMPORARY).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").isNotEmpty());
        // 30 Sinhala letters are 90 bytes, more than BCrypt accepts
        change(token, TEMPORARY, "ක".repeat(30)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").isNotEmpty());
    }

    @Test
    void accessTokensFromBeforeTheSessionsWereEndedStopWorking() throws Exception {
        String token = accessToken();
        change(token, TEMPORARY, NEW).andExpect(status().isOk());
        token = JsonPath.read(login(NEW).andReturn().getResponse().getContentAsString(), "$.data.accessToken");
        callWith(token).andExpect(status().isOk());

        User user = userRepo.findByEmail("officer@test.lk").orElseThrow();
        user.setSessionsValidFrom(LocalDateTime.now(ZoneId.of("Asia/Colombo")).plusSeconds(5));
        userRepo.save(user);
        callWith(token).andExpect(status().isUnauthorized());
    }

    @Test
    void changingAPasswordNeedsLogin() throws Exception {
        change("garbage", TEMPORARY, NEW).andExpect(status().isUnauthorized());
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"officer@test.lk\",\"password\":\"%s\"}".formatted(password)));
    }

    private String accessToken() throws Exception {
        return JsonPath.read(login(TEMPORARY).andReturn().getResponse().getContentAsString(), "$.data.accessToken");
    }

    private ResultActions refresh(String token) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(token)));
    }

    private ResultActions change(String token, String current, String next) throws Exception {
        return mvc.perform(post("/api/v1/account/change-password").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next)));
    }

    private ResultActions callWith(String token) throws Exception {
        return mvc.perform(get(PROTECTED).header("Authorization", "Bearer " + token));
    }
}
