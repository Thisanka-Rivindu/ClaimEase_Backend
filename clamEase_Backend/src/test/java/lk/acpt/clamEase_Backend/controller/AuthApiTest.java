package lk.acpt.clamEase_Backend.controller;

import com.jayway.jsonpath.JsonPath;
import lk.acpt.clamEase_Backend.entity.RefreshToken;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lk.acpt.clamEase_Backend.repo.RefreshTokenRepo;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Drives the real security chain, services and repos through HTTP, on an in-memory database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthApiTest.ProbeController.class)
class AuthApiTest {

    private static final String PASSWORD = "Secret@123";
    private static final String HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

    @Autowired MockMvc mvc;
    @Autowired UserRepo userRepo;
    @Autowired RefreshTokenRepo refreshTokenRepo;
    @Autowired JdbcTemplate jdbc;

    /** Protected endpoints to test against, until real ones exist. */
    @RestController
    static class ProbeController {
        @GetMapping("/api/v1/probe/any")
        String any() {
            return "ok";
        }

        @GetMapping("/api/v1/probe/manager")
        @PreAuthorize("hasRole('MANAGER')")
        String manager() {
            return "ok";
        }

        @GetMapping("/api/v1/probe/crash")
        String crash() {
            throw new IllegalStateException("internal detail");
        }
    }

    @BeforeEach
    void setUp() {
        refreshTokenRepo.deleteAll();
        userRepo.deleteAll();
        userRepo.save(User.builder().fullName("Test Officer").email("officer@test.lk").nic("912345678V")
                .passwordHash(HASH).role(Role.OFFICER).status(UserStatus.ACTIVE).build());
    }

    @Test
    void loginReturnsTokensAndUserWithoutPasswordHash() throws Exception {
        login("officer@test.lk", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.id").isNumber())
                .andExpect(jsonPath("$.data.user.fullName").value("Test Officer"))
                .andExpect(jsonPath("$.data.user.role").value("OFFICER"))
                .andExpect(jsonPath("$.data.user.passwordHash").doesNotExist());
        assertThat(officer().getLastLoginAt()).isNotNull();
    }

    @Test
    void loginIsAudited() throws Exception {
        login("officer@test.lk", PASSWORD).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select count(*) from audit_logs where action = 'LOGIN' and user_id = ?",
                Integer.class, officer().getId())).isEqualTo(1);
    }

    @Test
    void loginAcceptsNicAndIgnoresCase() throws Exception {
        login("912345678v", PASSWORD).andExpect(status().isOk());
        login(" Officer@Test.lk ", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void wrongPasswordUnknownUserAndInactiveUserLookTheSame() throws Exception {
        expectBadLogin(login("officer@test.lk", "wrong"));
        expectBadLogin(login("nobody@test.lk", PASSWORD));
        deactivateOfficer();
        expectBadLogin(login("officer@test.lk", PASSWORD));
    }

    @Test
    void blankLoginReturnsFieldErrors() throws Exception {
        login("", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.identifier").isNotEmpty())
                .andExpect(jsonPath("$.errors.password").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/auth/login"));
    }

    @Test
    void malformedJsonIsBadRequest() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void refreshTokenIsStoredHashedOnly() throws Exception {
        String refresh = read(login("officer@test.lk", PASSWORD), "refreshToken");

        assertThat(refreshTokenRepo.findAll()).singleElement()
                .satisfies(t -> assertThat(t.getTokenHash()).hasSize(64).isNotEqualTo(refresh));
    }

    @Test
    void refreshRotatesTokensAndOldOneStopsWorking() throws Exception {
        String first = read(login("officer@test.lk", PASSWORD), "refreshToken");

        ResultActions refreshed = sendToken("refresh", first).andExpect(status().isOk());
        String second = read(refreshed, "refreshToken");

        assertThat(second).isNotEqualTo(first);
        callWith(read(refreshed, "accessToken"), "/api/v1/probe/any").andExpect(status().isOk());
        sendToken("refresh", first).andExpect(status().isUnauthorized());
        sendToken("refresh", second).andExpect(status().isOk());
    }

    @Test
    void refreshRejectsUnknownExpiredAndInactiveUsersTokens() throws Exception {
        sendToken("refresh", "made-up").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));

        String expired = read(login("officer@test.lk", PASSWORD), "refreshToken");
        RefreshToken stored = refreshTokenRepo.findAll().get(0);
        stored.setExpiresAt(LocalDateTime.now().minusDays(2));
        refreshTokenRepo.save(stored);
        sendToken("refresh", expired).andExpect(status().isUnauthorized());

        String valid = read(login("officer@test.lk", PASSWORD), "refreshToken");
        deactivateOfficer();
        sendToken("refresh", valid).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesRefreshTokenAndCanBeRepeated() throws Exception {
        String refresh = read(login("officer@test.lk", PASSWORD), "refreshToken");

        sendToken("logout", refresh).andExpect(status().isOk());
        sendToken("logout", refresh).andExpect(status().isOk());
        sendToken("refresh", refresh).andExpect(status().isUnauthorized());
    }

    @Test
    void protectedUrlNeedsValidToken() throws Exception {
        mvc.perform(get("/api/v1/probe/any"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/v1/probe/any"));
        callWith("garbage", "/api/v1/probe/any").andExpect(status().isUnauthorized());
        callWith(accessToken(), "/api/v1/probe/any").andExpect(status().isOk());
    }

    @Test
    void deactivatedUserLosesAccessImmediately() throws Exception {
        String token = accessToken();
        deactivateOfficer();
        callWith(token, "/api/v1/probe/any").andExpect(status().isUnauthorized());
    }

    @Test
    void wrongRoleIsForbidden() throws Exception {
        callWith(accessToken(), "/api/v1/probe/manager")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void unknownUrlIs404AndWrongMethodIs405() throws Exception {
        callWith(accessToken(), "/api/v1/nothing-here")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void unexpectedErrorHidesDetails() throws Exception {
        String body = callWith(accessToken(), "/api/v1/probe/crash")
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("INTERNAL_ERROR"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("internal detail");
    }

    @Test
    void corsPreflightAllowsOnlyTheFrontend() throws Exception {
        mvc.perform(options("/api/v1/probe/any").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options("/api/v1/probe/any").header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    private ResultActions login(String identifier, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(identifier, password)));
    }

    private ResultActions sendToken(String action, String refreshToken) throws Exception {
        return mvc.perform(post("/api/v1/auth/" + action).contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)));
    }

    private ResultActions callWith(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    private String accessToken() throws Exception {
        return read(login("officer@test.lk", PASSWORD), "accessToken");
    }

    private static String read(ResultActions result, String field) throws Exception {
        String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data." + field);
    }

    private static void expectBadLogin(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Invalid login details"));
    }

    private User officer() {
        return userRepo.findByEmail("officer@test.lk").orElseThrow();
    }

    private void deactivateOfficer() {
        User user = officer();
        user.setStatus(UserStatus.INACTIVE);
        userRepo.save(user);
    }
}
