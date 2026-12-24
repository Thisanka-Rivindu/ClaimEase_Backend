package lk.acpt.clamEase_Backend.controller;

import com.jayway.jsonpath.JsonPath;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import lk.acpt.clamEase_Backend.security.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserApiTest {

    private static final String URL = "/api/v1/admin/users";
    private static final String REASON = "{\"reason\":\"Asked by phone\"}";

    @Autowired MockMvc mvc;
    @Autowired UserRepo userRepo;
    @Autowired JwtUtil jwtUtil;
    @Autowired JdbcTemplate jdbc;

    User admin;

    @BeforeEach
    void setUp() {
        clean();
        admin = userRepo.save(User.builder().fullName("Admin").email("admin@test.lk").passwordHash("x")
                .role(Role.ADMIN).status(UserStatus.ACTIVE).build());
    }

    @AfterEach
    void clean() {
        for (String table : List.of("audit_logs", "refresh_tokens", "users")) {
            jdbc.execute("delete from " + table);
        }
    }

    @Test
    void addedUserLogsInWithTheTemporaryPasswordAndMustChangeIt() throws Exception {
        String response = create(body("Kamala Silva", " Kamala@Test.lk ", "912345678v", "POLICYHOLDER"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.user.email").value("kamala@test.lk"))
                .andExpect(jsonPath("$.data.user.nic").value("912345678V"))
                .andExpect(jsonPath("$.data.user.phone").value("0771234567"))
                .andExpect(jsonPath("$.data.user.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String password = JsonPath.read(response, "$.data.temporaryPassword");

        assertThat(password).hasSize(12);
        assertThat(userRepo.findByEmail("kamala@test.lk").orElseThrow().getPhone()).isEqualTo("+94771234567");
        login("kamala@test.lk", password).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.mustChangePassword").value(true));
        assertThat(jdbc.queryForList("select * from audit_logs where action = 'CREATE'")).singleElement()
                .satisfies(row -> assertThat(row.toString()).doesNotContain(password));
    }

    @Test
    void badDetailsAreReportedOnTheField() throws Exception {
        create("{\"email\":\"nope\",\"nic\":\"123\",\"phone\":\"011\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").isNotEmpty())
                .andExpect(jsonPath("$.errors.email").isNotEmpty())
                .andExpect(jsonPath("$.errors.nic").isNotEmpty())
                .andExpect(jsonPath("$.errors.phone").isNotEmpty())
                .andExpect(jsonPath("$.errors.role").isNotEmpty());
        create(body("Kamala", "k@test.lk", "", "POLICYHOLDER")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.nic").isNotEmpty());
    }

    @Test
    void emailAndNicBelongToOneUserButNicIsOptionalForStaff() throws Exception {
        create(body("One", "one@test.lk", "912345678V", "POLICYHOLDER")).andExpect(status().isCreated());
        create(body("Two", "ONE@test.lk", "922345678V", "POLICYHOLDER")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.email").isNotEmpty());
        create(body("Two", "two@test.lk", "912345678v", "POLICYHOLDER")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.nic").isNotEmpty());
        create(body("Three", "three@test.lk", "", "OFFICER")).andExpect(status().isCreated());
        create(body("Four", "four@test.lk", "", "GARAGE")).andExpect(status().isCreated());
    }

    @Test
    void updateNeedsReasonKeepsRoleAndIsAudited() throws Exception {
        long id = createId("Kamala", "kamala@test.lk", "POLICYHOLDER");
        String changed = body("Kamala Perera", "kamala@test.lk", "912345678V", "ADMIN");

        send(put(URL + "/" + id), changed).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.reason").isNotEmpty());
        send(put(URL + "/" + id), changed.replace("}", ",\"reason\":\"Married\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Kamala Perera"))
                .andExpect(jsonPath("$.data.role").value("POLICYHOLDER"));
        assertThat(jdbc.queryForObject("select reason from audit_logs where action = 'UPDATE'", String.class))
                .isEqualTo("Married");
    }

    @Test
    void deactivatedUserIsLoggedOutUntilReactivated() throws Exception {
        String response = create(body("Kamala", "k@test.lk", "912345678V", "POLICYHOLDER"))
                .andReturn().getResponse().getContentAsString();
        long id = JsonPath.<Number>read(response, "$.data.user.id").longValue();
        String password = JsonPath.read(response, "$.data.temporaryPassword");
        String refreshToken = JsonPath.read(
                login("k@test.lk", password).andReturn().getResponse().getContentAsString(), "$.data.refreshToken");

        act(id, "deactivate").andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("INACTIVE"));
        login("k@test.lk", password).andExpect(status().isUnauthorized());
        act(id, "deactivate").andExpect(status().is(422));
        act(id, "reset-password").andExpect(status().is(422));

        act(id, "reactivate").andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ACTIVE"));
        act(id, "reactivate").andExpect(status().is(422));
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken))).andExpect(status().isUnauthorized());
        login("k@test.lk", password).andExpect(status().isOk());
    }

    @Test
    void resetReplacesThePassword() throws Exception {
        String created = create(body("Kamala", "k@test.lk", "912345678V", "POLICYHOLDER"))
                .andReturn().getResponse().getContentAsString();
        long id = JsonPath.<Number>read(created, "$.data.user.id").longValue();
        String reset = act(id, "reset-password").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        login("k@test.lk", JsonPath.read(created, "$.data.temporaryPassword")).andExpect(status().isUnauthorized());
        login("k@test.lk", JsonPath.read(reset, "$.data.temporaryPassword")).andExpect(status().isOk());
    }

    @Test
    void adminsCannotLockThemselvesOut() throws Exception {
        act(admin.getId(), "deactivate").andExpect(status().is(422));
        act(admin.getId(), "reset-password").andExpect(status().is(422));
    }

    @Test
    void actionsNeedAReasonAndAnExistingUser() throws Exception {
        long id = createId("Kamala", "k@test.lk", "POLICYHOLDER");
        for (String action : List.of("deactivate", "reactivate", "reset-password")) {
            send(post(URL + "/" + id + "/" + action), "{\"reason\":\" \"}").andExpect(status().isBadRequest());
            act(999999L, action).andExpect(status().isNotFound());
        }
    }

    @Test
    void listFiltersByStatusAndMasksNicButDetailShowsIt() throws Exception {
        long id = createId("Kamala", "k@test.lk", "POLICYHOLDER");
        act(id, "deactivate").andExpect(status().isOk());

        send(get(URL + "?status=INACTIVE"), "").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].fullName", contains("Kamala")))
                .andExpect(jsonPath("$.data.content[0].nic").value("******678V"));
        send(get(URL + "?status=ACTIVE"), "").andExpect(jsonPath("$.data.content[*].fullName", contains("Admin")));
        send(get(URL + "/" + id), "").andExpect(jsonPath("$.data.nic").value("912345678V"));
    }

    @Test
    void onlyAdminsManageUsers() throws Exception {
        long id = createId("Officer", "officer@test.lk", "OFFICER");
        User officer = userRepo.findById(id).orElseThrow();
        officer.setMustChangePassword(false);
        admin = userRepo.save(officer); // send as the officer from here on

        send(get(URL + "/" + id), "").andExpect(status().isForbidden());
        create(body("X", "x@test.lk", "", "ADMIN")).andExpect(status().isForbidden());
        act(id, "reset-password").andExpect(status().isForbidden());
    }

    private static String body(String name, String email, String nic, String role) {
        return "{\"fullName\":\"%s\",\"email\":\"%s\",\"nic\":\"%s\",\"phone\":\"0771234567\",\"role\":\"%s\"}"
                .formatted(name, email, nic, role);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body).header("Authorization",
                "Bearer " + jwtUtil.generateAccessToken(admin.getId(), admin.getRole())));
    }

    private ResultActions create(String body) throws Exception {
        return send(post(URL), body);
    }

    private long createId(String name, String email, String role) throws Exception {
        String response = create(body(name, email, "912345678V", role)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(response, "$.data.user.id").longValue();
    }

    private ResultActions act(long id, String action) throws Exception {
        return send(post(URL + "/" + id + "/" + action), REASON);
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }
}
