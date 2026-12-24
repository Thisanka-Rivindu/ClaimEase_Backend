package lk.acpt.clamEase_Backend.config;

import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** Creates one demo user per role, e.g. officer@claimease.lk. Development only. */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements ApplicationRunner {

    private final UserRepo userRepo;
    private final PasswordEncoder passwordEncoder;
    private final String password;

    public DataSeeder(UserRepo userRepo, PasswordEncoder passwordEncoder,
                      @Value("${app.seed.password}") String password) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (Role role : Role.values()) {
            String name = role.name().toLowerCase(Locale.ROOT);
            String email = name + "@claimease.lk";
            if (!userRepo.existsByEmail(email)) {
                userRepo.save(User.builder()
                        .fullName("Demo " + name)
                        .email(email)
                        .passwordHash(passwordEncoder.encode(password))
                        .role(role)
                        .status(UserStatus.ACTIVE)
                        .build());
                log.info("Created demo user {}", email);
            }
        }
    }
}
