package lk.acpt.clamEase_Backend.service.impl;

import jakarta.persistence.criteria.Predicate;
import lk.acpt.clamEase_Backend.dto.PageResponse;
import lk.acpt.clamEase_Backend.dto.request.PolicyRequestDto;
import lk.acpt.clamEase_Backend.dto.request.PolicyUpdateRequestDto;
import lk.acpt.clamEase_Backend.dto.request.VehicleRequestDto;
import lk.acpt.clamEase_Backend.dto.response.PolicyResponseDto;
import lk.acpt.clamEase_Backend.entity.Policy;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.Vehicle;
import lk.acpt.clamEase_Backend.entity.enums.AuditAction;
import lk.acpt.clamEase_Backend.entity.enums.CoverType;
import lk.acpt.clamEase_Backend.entity.enums.PolicyStatus;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lk.acpt.clamEase_Backend.exception.BadRequestException;
import lk.acpt.clamEase_Backend.exception.BusinessRuleException;
import lk.acpt.clamEase_Backend.exception.DuplicateResourceException;
import lk.acpt.clamEase_Backend.exception.InvalidFieldException;
import lk.acpt.clamEase_Backend.exception.ResourceNotFoundException;
import lk.acpt.clamEase_Backend.repo.PolicyRepo;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import lk.acpt.clamEase_Backend.repo.VehicleRepo;
import lk.acpt.clamEase_Backend.security.AuthenticatedUser;
import lk.acpt.clamEase_Backend.security.SecurityUtil;
import lk.acpt.clamEase_Backend.service.AuditService;
import lk.acpt.clamEase_Backend.service.PolicyService;
import lk.acpt.clamEase_Backend.util.PiiMasker;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PolicyServiceImpl implements PolicyService {

    private static final String ENTITY = "Policy";
    private static final Set<String> SORT_FIELDS =
            Set.of("createdAt", "policyNumber", "validFrom", "validTo", "coverAmountLkr");

    private final PolicyRepo policyRepo;
    private final VehicleRepo vehicleRepo;
    private final UserRepo userRepo;
    private final AuditService auditService;
    private final ModelMapper modelMapper;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PolicyResponseDto> search(String search, PolicyStatus status, CoverType coverType,
                                                  Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new BadRequestException("Cannot sort by " + order.getProperty());
            }
        }
        return PageResponse.of(policyRepo.findAll(matching(search, status, coverType), pageable).map(this::toDto));
    }

    @Override
    @Transactional(readOnly = true)
    public PolicyResponseDto get(Long id) {
        Policy policy = find(id);
        // Same answer as a missing policy, so other people's policies are not revealed
        ownerFilter().filter(ownerId -> !ownerId.equals(policy.getPolicyholder().getId())).ifPresent(ownerId -> {
            throw notFound();
        });
        return toDto(policy);
    }

    @Override
    @Transactional
    public PolicyResponseDto create(PolicyRequestDto request) {
        checkFields(request);
        checkNumberIsFree(normalise(request.getPolicyNumber()));
        Policy policy = new Policy();
        policy.setStatus(PolicyStatus.ACTIVE);
        apply(request, policy);

        PolicyResponseDto created = toDto(policyRepo.save(policy));
        auditService.log(AuditAction.CREATE, ENTITY, policy.getId(), null, created, null);
        return created;
    }

    @Override
    @Transactional
    public PolicyResponseDto update(Long id, PolicyUpdateRequestDto request) {
        Policy policy = findNotCancelled(id);
        checkFields(request);
        String number = normalise(request.getPolicyNumber());
        if (!number.equals(policy.getPolicyNumber())) {
            checkNumberIsFree(number);
        }
        PolicyResponseDto before = toDto(policy);
        apply(request, policy);

        PolicyResponseDto after = toDto(policy);
        auditService.log(AuditAction.UPDATE, ENTITY, id, before, after, request.getReason().trim());
        return after;
    }

    @Override
    @Transactional
    public PolicyResponseDto deactivate(Long id, String reason) {
        Policy policy = findNotCancelled(id);
        PolicyResponseDto before = toDto(policy);
        policy.setStatus(PolicyStatus.CANCELLED);

        PolicyResponseDto after = toDto(policy);
        auditService.log(AuditAction.DEACTIVATE, ENTITY, id, before, after, reason.trim());
        return after;
    }

    private Specification<Policy> matching(String search, PolicyStatus status, CoverType coverType) {
        LocalDate today = LocalDate.now(clock);
        return (policy, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            ownerFilter().ifPresent(ownerId -> all.add(cb.equal(policy.get("policyholder").get("id"), ownerId)));
            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                all.add(cb.or(
                        cb.like(cb.lower(policy.get("policyNumber")), like),
                        cb.like(cb.lower(policy.get("vehicle").get("registrationNo")), like),
                        cb.like(cb.lower(policy.get("policyholder").get("fullName")), like)));
            }
            if (coverType != null) {
                all.add(cb.equal(policy.get("coverType"), coverType));
            }
            if (status == PolicyStatus.CANCELLED) {
                all.add(cb.equal(policy.get("status"), PolicyStatus.CANCELLED));
            } else if (status != null) {
                all.add(cb.equal(policy.get("status"), PolicyStatus.ACTIVE));
                all.add(status == PolicyStatus.EXPIRED
                        ? cb.lessThan(policy.<LocalDate>get("validTo"), today)
                        : cb.greaterThanOrEqualTo(policy.<LocalDate>get("validTo"), today));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }

    /** The only policyholder whose policies the current user may see, or empty for staff. */
    private static Optional<Long> ownerFilter() {
        AuthenticatedUser user = SecurityUtil.requireUser();
        return user.role() == Role.POLICYHOLDER ? Optional.of(user.id()) : Optional.empty();
    }

    private Policy find(Long id) {
        return policyRepo.findById(id).orElseThrow(PolicyServiceImpl::notFound);
    }

    private Policy findNotCancelled(Long id) {
        Policy policy = find(id);
        if (policy.getStatus() == PolicyStatus.CANCELLED) {
            throw new BusinessRuleException("A cancelled policy cannot be changed");
        }
        return policy;
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Policy not found");
    }

    private void checkFields(PolicyRequestDto request) {
        if (request.getValidTo().isBefore(request.getValidFrom())) {
            throw new InvalidFieldException("validTo", "End date must be after the start date");
        }
        if (request.getExcessLkr().compareTo(request.getCoverAmountLkr()) >= 0) {
            throw new InvalidFieldException("excessLkr", "Excess must be less than the cover amount");
        }
        // Next year's models are sold early
        if (request.getVehicle().getYear() > LocalDate.now(clock).getYear() + 1) {
            throw new InvalidFieldException("vehicle.year", "Year cannot be in the future");
        }
    }

    private void checkNumberIsFree(String policyNumber) {
        if (policyRepo.existsByPolicyNumber(policyNumber)) {
            throw new DuplicateResourceException("policyNumber", "Policy number " + policyNumber + " already exists");
        }
    }

    private void apply(PolicyRequestDto request, Policy policy) {
        User policyholder = userRepo.findById(request.getPolicyholderId())
                // A policy can stay with a policyholder who has since become inactive
                .filter(u -> u == policy.getPolicyholder()
                        || u.getRole() == Role.POLICYHOLDER && u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new InvalidFieldException("policyholderId", "Choose an active policyholder"));
        Vehicle vehicle = saveVehicle(request.getVehicle(), policy.getVehicle());

        policy.setPolicyNumber(normalise(request.getPolicyNumber()));
        policy.setPolicyholder(policyholder);
        policy.setVehicle(vehicle);
        policy.setCoverType(request.getCoverType());
        policy.setAddOns(request.getAddOns() == null ? new HashSet<>() : new HashSet<>(request.getAddOns()));
        policy.setCoverAmountLkr(request.getCoverAmountLkr());
        policy.setExcessLkr(request.getExcessLkr());
        policy.setValidFrom(request.getValidFrom());
        policy.setValidTo(request.getValidTo());
    }

    /**
     * Uses the vehicle that already has this registration number, if any. Its chassis number must match,
     * unless it is the policy's own vehicle and is being corrected.
     */
    private Vehicle saveVehicle(VehicleRequestDto request, Vehicle current) {
        String registrationNo = normalise(request.getRegistrationNo());
        String chassisNo = normalise(request.getChassisNo());
        Vehicle existing = vehicleRepo.findByRegistrationNo(registrationNo).orElse(null);
        if (existing != null && existing != current && !existing.getChassisNo().equals(chassisNo)) {
            throw new DuplicateResourceException("vehicle.chassisNo",
                    "Vehicle " + registrationNo + " is already recorded with a different chassis number");
        }
        Vehicle vehicle = existing != null ? existing : current != null ? current : new Vehicle();
        vehicle.setRegistrationNo(registrationNo);
        vehicle.setMake(request.getMake().trim());
        vehicle.setModel(request.getModel().trim());
        vehicle.setYear(request.getYear());
        vehicle.setVehicleType(request.getVehicleType());
        vehicle.setChassisNo(chassisNo);
        vehicle.setEngineNo(normalise(request.getEngineNo()));
        return vehicleRepo.save(vehicle);
    }

    private static String normalise(String value) {
        return value.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }

    private PolicyResponseDto toDto(Policy policy) {
        PolicyResponseDto dto = modelMapper.map(policy, PolicyResponseDto.class);
        dto.setAddOns(new HashSet<>(policy.getAddOns()));
        dto.setStatus(policy.statusOn(LocalDate.now(clock)));
        dto.getPolicyholder().setNic(PiiMasker.mask(policy.getPolicyholder().getNic()));
        return dto;
    }
}
