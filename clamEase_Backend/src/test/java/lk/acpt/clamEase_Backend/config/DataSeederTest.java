package lk.acpt.clamEase_Backend.config;

import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.repo.PolicyRepo;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.seed.enabled=true",
        "app.seed.password=Seed@12345",
        "spring.datasource.url=jdbc:h2:mem:seed;MODE=MySQL;DB_CLOSE_DELAY=-1"})
@ActiveProfiles("test")
class DataSeederTest {

    @Autowired UserRepo userRepo;
    @Autowired PolicyRepo policyRepo;
    @Autowired ObjectProvider<ApplicationRunner> runners;

    @Test
    void createsOneUserPerRoleAndDemoPoliciesOnlyOnce() throws Exception {
        for (ApplicationRunner runner : runners) {
            runner.run(null); // second run: startup already ran it
        }

        assertThat(userRepo.findAll()).extracting(User::getRole).containsExactlyInAnyOrder(Role.values());
        assertThat(userRepo.findAll()).allSatisfy(u -> assertThat(u.getCreatedAt()).isNotNull());
        assertThat(policyRepo.count()).isEqualTo(2);
    }
}
