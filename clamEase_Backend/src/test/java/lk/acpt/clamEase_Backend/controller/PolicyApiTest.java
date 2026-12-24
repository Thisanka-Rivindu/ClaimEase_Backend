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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PolicyApiTest {

    private static final String URL = "/api/v1/policies";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Colombo"));
    private static final String CSV_HEADER = "policyNumber,policyholderNic,registrationNo,make,model,year,vehicleType,"
            + "chassisNo,engineNo,coverType,addOns,coverAmountLkr,excessLkr,validFrom,validTo\n";

    @Autowired MockMvc mvc;
    @Autowired UserRepo userRepo;
    @Autowired JwtUtil jwtUtil;
    @Autowired JdbcTemplate jdbc;

    User admin;
    User kamala;
    User sunil;

    @BeforeEach
    void setUp() {
        clean();
        admin = user("Admin", Role.ADMIN, null);
        kamala = user("Kamala Silva", Role.POLICYHOLDER, "199012345678");
        sunil = user("Sunil Fernando", Role.POLICYHOLDER, "912345678V");
    }

    @AfterEach
    void clean() {
        for (String table : List.of("policy_add_ons", "policies", "vehicles", "audit_logs", "refresh_tokens", "users")) {
            jdbc.execute("delete from " + table);
        }
    }

    // ---------- Create ----------

    @Test
    void adminCreatesPolicyAndItIsAudited() throws Exception {
        create(body("P-1", " wp cab-1234 ", kamala))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.policyNumber").value("P-1"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.coverAmountLkr").value(5000000.50))
                .andExpect(jsonPath("$.data.addOns", contains("NATURAL_DISASTER")))
                .andExpect(jsonPath("$.data.vehicle.registrationNo").value("WP CAB-1234"))
                .andExpect(jsonPath("$.data.policyholder.fullName").value("Kamala Silva"))
                .andExpect(jsonPath("$.data.policyholder.passwordHash").doesNotExist());

        Map<String, Object> audit = jdbc.queryForMap("select * from audit_logs");
        assertThat(audit).containsEntry("ACTION", "CREATE").containsEntry("ENTITY_TYPE", "Policy")
                .containsEntry("USER_ID", admin.getId()).containsEntry("ROLE", "ADMIN");
        assertThat(audit.get("IP_ADDRESS")).isEqualTo("127.0.0.1");
        assertThat(jdbc.queryForObject("select cast(new_value as varchar) from audit_logs", String.class))
                .contains("P-1");
    }

    @Test
    void invalidFieldsAreReportedByName() throws Exception {
        create("{\"vehicle\":{\"registrationNo\":\"nonsense\"},\"coverAmountLkr\":-1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.policyNumber").isNotEmpty())
                .andExpect(jsonPath("$.errors.policyholderId").isNotEmpty())
                .andExpect(jsonPath("$.errors.coverAmountLkr").isNotEmpty())
                .andExpect(jsonPath("$.errors['vehicle.registrationNo']").isNotEmpty())
                .andExpect(jsonPath("$.errors['vehicle.make']").isNotEmpty());
    }

    @Test
    void crossFieldRulesAreReportedOnTheField() throws Exception {
        String valid = body("P-1", "CAB-1234", kamala);
        create(valid.replace(TODAY.plusDays(300).toString(), TODAY.minusDays(200).toString()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.validTo").isNotEmpty());
        create(valid.replace("\"excessLkr\":25000", "\"excessLkr\":5000001"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.excessLkr").isNotEmpty());
        create(valid.replace("2018", String.valueOf(TODAY.getYear() + 2)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors['vehicle.year']").isNotEmpty());
        create(body("P-1", "CAB-1234", admin))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.policyholderId").isNotEmpty());
    }

    @Test
    void duplicatePolicyNumberIsRefused() throws Exception {
        create(body("P-1", "CAB-1234", kamala)).andExpect(status().isCreated());
        create(body("p-1", "CAB-9999", kamala))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE"))
                .andExpect(jsonPath("$.errors.policyNumber").isNotEmpty());
    }

    @Test
    void renewalReusesVehicleButRefusesAnotherChassis() throws Exception {
        create(body("P-1", "CAB-1234", kamala)).andExpect(status().isCreated());
        create(body("P-2", "CAB-1234", kamala)).andExpect(status().isCreated());
        assertThat(count("vehicles")).isEqualTo(1);

        create(body("P-3", "CAB-1234", kamala).replace("CH-CAB-1234", "CH-OTHER"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors['vehicle.chassisNo']").isNotEmpty());
    }

    // ---------- Read ----------

    @Test
    void policyholderSeesOnlyTheirOwnPolicies() throws Exception {
        long mine = createId(body("P-1", "CAB-1234", kamala));
        long other = createId(body("P-2", "CAB-5678", sunil));

        send(get(URL), kamala).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].policyNumber", contains("P-1")));
        send(get(URL + "/" + mine), kamala).andExpect(status().isOk());
        send(get(URL + "/" + other), kamala).andExpect(status().isNotFound());
        send(get(URL + "/999999"), admin).andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminsChangePoliciesButStaffCanRead() throws Exception {
        long id = createId(body("P-1", "CAB-1234", kamala));
        User officer = user("Officer", Role.OFFICER, null);
        User garage = user("Garage", Role.GARAGE, null);

        send(get(URL + "/" + id), officer).andExpect(status().isOk());
        send(get(URL), garage).andExpect(status().isForbidden());
        for (User user : List.of(officer, kamala)) {
            send(json(post(URL), body("P-9", "CAB-1234", kamala)), user).andExpect(status().isForbidden());
            send(json(put(URL + "/" + id), withReason(body("P-9", "CAB-1234", kamala), "x")), user)
                    .andExpect(status().isForbidden());
            send(json(post(URL + "/" + id + "/deactivate"), "{\"reason\":\"x\"}"), user)
                    .andExpect(status().isForbidden());
            send(multipart(URL + "/import").file(csv("")), user).andExpect(status().isForbidden());
        }
    }

    @Test
    void searchesFiltersAndPages() throws Exception {
        create(body("P-1", "CAB-1234", kamala)).andExpect(status().isCreated());
        create(body("P-2", "CAB-5678", sunil)).andExpect(status().isCreated());
        createId(expired("P-3", "KX-1111", sunil));
        long cancelled = createId(body("P-4", "KX-2222", sunil));
        deactivate(cancelled, "Sold vehicle").andExpect(status().isOk());

        expectFound("search=cab-12", "P-1");
        expectFound("search=sunil&status=ACTIVE", "P-2");
        expectFound("search=p-3", "P-3");
        expectFound("status=EXPIRED", "P-3");
        expectFound("status=CANCELLED", "P-4");
        send(get(URL + "?coverType=THIRD_PARTY"), admin).andExpect(jsonPath("$.data.content", hasSize(0)));
        send(get(URL + "?size=2&page=1&sort=policyNumber,asc"), admin)
                .andExpect(jsonPath("$.data.content[*].policyNumber", contains("P-3", "P-4")))
                .andExpect(jsonPath("$.data.totalElements").value(4))
                .andExpect(jsonPath("$.data.totalPages").value(2));
        send(get(URL + "?sort=policyholder.passwordHash"), admin).andExpect(status().isBadRequest());
        send(get(URL + "?status=NOPE"), admin).andExpect(status().isBadRequest());
    }

    // ---------- Update and deactivate ----------

    @Test
    void updateChangesPolicyAndAuditsOldAndNewValues() throws Exception {
        long id = createId(body("P-1", "CAB-1234", kamala));
        String changed = body("P-1", "CAB-1234", kamala).replace("5000000.50", "7000000").replace("Toyota", "Honda");

        send(json(put(URL + "/" + id), changed), admin)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.reason").isNotEmpty());
        send(json(put(URL + "/" + id), withReason(changed, "Customer raised cover")), admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.coverAmountLkr").value(7000000))
                .andExpect(jsonPath("$.data.vehicle.make").value("Honda"));

        Map<String, Object> audit = jdbc.queryForMap("select reason, cast(old_value as varchar) as o, "
                + "cast(new_value as varchar) as n from audit_logs where action = 'UPDATE'");
        assertThat(audit).containsEntry("REASON", "Customer raised cover");
        assertThat(audit.get("O").toString()).contains("5000000.5").contains("Toyota");
        assertThat(audit.get("N").toString()).contains("7000000").contains("Honda");
    }

    @Test
    void updateCannotTakeAnotherPolicysNumber() throws Exception {
        createId(body("P-1", "CAB-1234", kamala));
        long id = createId(body("P-2", "CAB-5678", kamala));
        send(json(put(URL + "/" + id), withReason(body("P-1", "CAB-5678", kamala), "typo")), admin)
                .andExpect(status().isConflict());
    }

    @Test
    void policyOfAnInactivePolicyholderCanBeEditedButNotGivenToOne() throws Exception {
        long kamalas = createId(body("P-1", "CAB-1234", kamala));
        long sunils = createId(body("P-2", "CAB-5678", sunil));
        kamala.setStatus(UserStatus.INACTIVE);
        userRepo.save(kamala);

        send(json(put(URL + "/" + kamalas), withReason(body("P-1", "CAB-1234", kamala), "typo")), admin)
                .andExpect(status().isOk());
        send(json(put(URL + "/" + sunils), withReason(body("P-2", "CAB-5678", kamala), "sold")), admin)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.policyholderId").isNotEmpty());
        create(body("P-3", "CAB-9999", kamala)).andExpect(status().isBadRequest());
    }

    @Test
    void deactivatedPolicyNeedsReasonAndCannotBeChangedAgain() throws Exception {
        long id = createId(body("P-1", "CAB-1234", kamala));

        deactivate(id, " ").andExpect(status().isBadRequest());
        deactivate(id, "Sold vehicle").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        deactivate(id, "Again").andExpect(status().is(422))
                .andExpect(jsonPath("$.error").value("BUSINESS_RULE_VIOLATION"));
        send(json(put(URL + "/" + id), withReason(body("P-1", "CAB-1234", kamala), "x")), admin)
                .andExpect(status().is(422));
        assertThat(jdbc.queryForObject("select reason from audit_logs where action = 'DEACTIVATE'", String.class))
                .isEqualTo("Sold vehicle");
    }

    // ---------- CSV import ----------

    @Test
    void importsValidCsv() throws Exception {
        String rows = row("P-1", "199012345678", "CAB-1234", "NATURAL_DISASTER|STRIKE_RIOT", "5000000")
                + row("P-2", "912345678v", "CAB-5678", "", "\"3000000.50\"");
        send(multipart(URL + "/import").file(csv("\uFEFF" + CSV_HEADER + rows)), admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRows").value(2))
                .andExpect(jsonPath("$.data.imported").value(2))
                .andExpect(jsonPath("$.data.errors", hasSize(0)));
        assertThat(count("policies")).isEqualTo(2);
        assertThat(count("policy_add_ons")).isEqualTo(2);
        assertThat(count("audit_logs")).isEqualTo(2);
    }

    @Test
    void importWithAnyBadRowSavesNothingAndListsEveryProblem() throws Exception {
        String rows = row("P-1", "199012345678", "CAB-1234", "", "5000000")
                + row("P-1", "199012345678", "CAB-5678", "", "5000000")
                + row("P-3", "000000000000", "CAB-5678", "", "5000000")
                + row("P-4", "199012345678", "???", "BAD_ADD_ON", "lots");
        send(multipart(URL + "/import").file(csv(CSV_HEADER + rows)), admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.imported").value(0))
                .andExpect(jsonPath("$.data.errors[?(@.row == 3)].field", contains("policyNumber")))
                .andExpect(jsonPath("$.data.errors[?(@.row == 4)].field", contains("policyholderNic")))
                .andExpect(jsonPath("$.data.errors[?(@.row == 5)].field",
                        containsInAnyOrder("registrationNo", "addOns", "coverAmountLkr")));
        assertThat(count("policies")).isZero();
        assertThat(count("vehicles")).isZero();
        assertThat(count("audit_logs")).isZero();
    }

    @Test
    void importRefusesUnusableFiles() throws Exception {
        send(multipart(URL + "/import").file(csv("policyNumber,make\nP-1,Toyota\n")), admin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("policyholderNic")));
        send(multipart(URL + "/import").file(csv("")), admin).andExpect(status().isBadRequest());
        send(multipart(URL + "/import").file(csv(CSV_HEADER)), admin).andExpect(status().isBadRequest());
        send(multipart(URL + "/import"), admin).andExpect(status().isBadRequest());
    }

    // ---------- Finding policyholders ----------

    @Test
    void adminFindsPolicyholdersWithMaskedNic() throws Exception {
        String url = "/api/v1/admin/users?role=POLICYHOLDER&search=";
        send(get(url + "kamala"), admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].fullName").value("Kamala Silva"))
                .andExpect(jsonPath("$.data.content[0].nic").value("********5678"))
                .andExpect(jsonPath("$.data.content[0].passwordHash").doesNotExist());
        send(get(url + "912345678V"), admin).andExpect(jsonPath("$.data.content", hasSize(1)));
        send(get(url + "admin"), admin).andExpect(jsonPath("$.data.content", hasSize(0)));
        send(get(url), kamala).andExpect(status().isForbidden());
    }

    // ---------- Helpers ----------

    private User user(String name, Role role, String nic) {
        return userRepo.save(User.builder().fullName(name).email(name.replace(" ", ".").toLowerCase() + "@test.lk")
                .nic(nic).passwordHash("x").role(role).status(UserStatus.ACTIVE).build());
    }

    private static String body(String number, String registrationNo, User holder) {
        return """
                {"policyNumber":"%s","policyholderId":%d,"coverType":"COMPREHENSIVE","addOns":["NATURAL_DISASTER"],
                 "coverAmountLkr":5000000.50,"excessLkr":25000,"validFrom":"%s","validTo":"%s",
                 "vehicle":{"registrationNo":"%s","make":"Toyota","model":"Axio","year":2018,"vehicleType":"CAR",
                            "chassisNo":"CH-%s","engineNo":"EN-1"}}""".formatted(number, holder.getId(),
                TODAY.minusDays(65), TODAY.plusDays(300), registrationNo, registrationNo.trim().toUpperCase());
    }

    private static String expired(String number, String registrationNo, User holder) {
        return body(number, registrationNo, holder)
                .replace(TODAY.plusDays(300).toString(), TODAY.minusDays(1).toString());
    }

    private static String withReason(String body, String reason) {
        return "{\"reason\":\"" + reason + "\"," + body.trim().substring(1);
    }

    private static String row(String number, String nic, String registrationNo, String addOns, String cover) {
        return String.join(",", number, nic, registrationNo, "Toyota", "Axio", "2018", "CAR", "CH-" + registrationNo,
                "EN-1", "COMPREHENSIVE", addOns, cover, "25000", "2026-01-01", "2026-12-31") + "\n";
    }

    private static MockMultipartFile csv(String content) {
        return new MockMultipartFile("file", "policies.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }

    private static <T extends AbstractMockHttpServletRequestBuilder<T>> T json(T request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private <T extends AbstractMockHttpServletRequestBuilder<T>> ResultActions send(T request, User as)
            throws Exception {
        return mvc.perform(request.header("Authorization",
                "Bearer " + jwtUtil.generateAccessToken(as.getId(), as.getRole())));
    }

    private ResultActions create(String body) throws Exception {
        return send(json(post(URL), body), admin);
    }

    private long createId(String body) throws Exception {
        String response = create(body).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(response, "$.data.id").longValue();
    }

    private ResultActions deactivate(long id, String reason) throws Exception {
        return send(json(post(URL + "/" + id + "/deactivate"), "{\"reason\":\"" + reason + "\"}"), admin);
    }

    private void expectFound(String query, String... numbers) throws Exception {
        send(get(URL + "?" + query), admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].policyNumber", contains(numbers)));
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
