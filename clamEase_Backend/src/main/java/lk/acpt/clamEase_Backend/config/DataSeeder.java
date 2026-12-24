package lk.acpt.clamEase_Backend.config;

import lk.acpt.clamEase_Backend.dto.request.PolicyRequestDto;
import lk.acpt.clamEase_Backend.dto.request.VehicleRequestDto;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.AddOn;
import lk.acpt.clamEase_Backend.entity.enums.CoverType;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lk.acpt.clamEase_Backend.entity.enums.VehicleType;
import lk.acpt.clamEase_Backend.repo.PolicyRepo;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import lk.acpt.clamEase_Backend.service.PolicyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

/** Creates one demo user per role, e.g. officer@claimease.lk, and two policies. Development only. */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements ApplicationRunner {

    private static final String DEMO_NIC = "199012345678";

    private final UserRepo userRepo;
    private final PolicyRepo policyRepo;
    private final PolicyService policyService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String password;

    public DataSeeder(UserRepo userRepo, PolicyRepo policyRepo, PolicyService policyService,
                      PasswordEncoder passwordEncoder, Clock clock, @Value("${app.seed.password}") String password) {
        this.userRepo = userRepo;
        this.policyRepo = policyRepo;
        this.policyService = policyService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (Role role : Role.values()) {
            seedUser(role);
        }
        if (policyRepo.count() == 0) {
            seedPolicies();
        }
    }

    private void seedUser(Role role) {
        String name = role.name().toLowerCase(Locale.ROOT);
        User user = userRepo.findByEmail(email(role)).orElse(null);
        if (user == null) {
            user = userRepo.save(User.builder()
                    .fullName("Demo " + name)
                    .email(email(role))
                    .passwordHash(passwordEncoder.encode(password))
                    .role(role)
                    .status(UserStatus.ACTIVE)
                    .build());
            log.info("Created demo user {}", user.getEmail());
        }
        // CSV import finds policyholders by NIC
        if (role == Role.POLICYHOLDER && user.getNic() == null && userRepo.findByNic(DEMO_NIC).isEmpty()) {
            user.setNic(DEMO_NIC);
            userRepo.save(user);
        }
    }

    private void seedPolicies() {
        Long policyholderId = userRepo.findByEmail(email(Role.POLICYHOLDER)).orElseThrow().getId();
        LocalDate today = LocalDate.now(clock);

        PolicyRequestDto car = policy("DEMO-0001", policyholderId, today.minusMonths(3));
        car.setVehicle(vehicle("WP CAB-1234", "Toyota", "Axio", 2018, VehicleType.CAR));
        car.setCoverType(CoverType.COMPREHENSIVE);
        car.setAddOns(Set.of(AddOn.NATURAL_DISASTER));
        car.setCoverAmountLkr(new BigDecimal("6500000"));
        car.setExcessLkr(new BigDecimal("25000"));
        policyService.create(car);

        PolicyRequestDto bike = policy("DEMO-0002", policyholderId, today.minusMonths(6));
        bike.setVehicle(vehicle("WP BFK-5678", "Honda", "Dio", 2020, VehicleType.MOTORCYCLE));
        bike.setCoverType(CoverType.THIRD_PARTY);
        bike.setCoverAmountLkr(new BigDecimal("500000"));
        bike.setExcessLkr(new BigDecimal("5000"));
        policyService.create(bike);
        log.info("Created 2 demo policies");
    }

    private static PolicyRequestDto policy(String number, Long policyholderId, LocalDate from) {
        PolicyRequestDto policy = new PolicyRequestDto();
        policy.setPolicyNumber(number);
        policy.setPolicyholderId(policyholderId);
        policy.setValidFrom(from);
        policy.setValidTo(from.plusYears(1).minusDays(1));
        return policy;
    }

    private static VehicleRequestDto vehicle(String registrationNo, String make, String model, int year,
                                             VehicleType type) {
        VehicleRequestDto vehicle = new VehicleRequestDto();
        vehicle.setRegistrationNo(registrationNo);
        vehicle.setMake(make);
        vehicle.setModel(model);
        vehicle.setYear(year);
        vehicle.setVehicleType(type);
        vehicle.setChassisNo("DEMO-CH-" + registrationNo);
        vehicle.setEngineNo("DEMO-EN-" + registrationNo);
        return vehicle;
    }

    private static String email(Role role) {
        return role.name().toLowerCase(Locale.ROOT) + "@claimease.lk";
    }
}
