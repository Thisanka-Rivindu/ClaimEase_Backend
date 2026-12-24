package lk.acpt.clamEase_Backend.service.impl;

import lk.acpt.clamEase_Backend.dto.PageResponse;
import lk.acpt.clamEase_Backend.dto.request.UserCreateRequestDto;
import lk.acpt.clamEase_Backend.dto.request.UserRequestDto;
import lk.acpt.clamEase_Backend.dto.request.UserUpdateRequestDto;
import lk.acpt.clamEase_Backend.dto.response.TemporaryPasswordResponseDto;
import lk.acpt.clamEase_Backend.dto.response.UserDetailResponseDto;
import lk.acpt.clamEase_Backend.dto.response.UserSummaryResponseDto;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.AuditAction;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lk.acpt.clamEase_Backend.exception.BusinessRuleException;
import lk.acpt.clamEase_Backend.exception.DuplicateResourceException;
import lk.acpt.clamEase_Backend.exception.InvalidFieldException;
import lk.acpt.clamEase_Backend.exception.ResourceNotFoundException;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import lk.acpt.clamEase_Backend.security.SecurityUtil;
import lk.acpt.clamEase_Backend.service.AuditService;
import lk.acpt.clamEase_Backend.service.AuthService;
import lk.acpt.clamEase_Backend.service.UserService;
import lk.acpt.clamEase_Backend.util.PiiMasker;
import lk.acpt.clamEase_Backend.util.TemporaryPasswordGenerator;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final String ENTITY = "User";
    private static final String COUNTRY_CODE = "+94";

    private final UserRepo userRepo;
    private final AuthService authService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;
    private final ModelMapper modelMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserSummaryResponseDto> search(Role role, UserStatus status, String search,
                                                       Pageable pageable) {
        Pageable byName = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("fullName", "id"));
        return PageResponse.of(userRepo.search(role, status, search.trim().toLowerCase(Locale.ROOT), byName)
                .map(this::toSummary));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetailResponseDto get(Long id) {
        return toDetail(find(id));
    }

    @Override
    @Transactional
    public TemporaryPasswordResponseDto create(UserCreateRequestDto request) {
        User user = new User();
        user.setRole(request.getRole());
        user.setStatus(UserStatus.ACTIVE);
        apply(request, user);
        String password = setTemporaryPassword(user);

        UserDetailResponseDto created = toDetail(userRepo.save(user));
        auditService.log(AuditAction.CREATE, ENTITY, user.getId(), null, created, null);
        return new TemporaryPasswordResponseDto(created, password);
    }

    @Override
    @Transactional
    public UserDetailResponseDto update(Long id, UserUpdateRequestDto request) {
        User user = find(id);
        UserDetailResponseDto before = toDetail(user);
        apply(request, user);
        return audited(AuditAction.UPDATE, user, before, request.getReason());
    }

    @Override
    @Transactional
    public UserDetailResponseDto deactivate(Long id, String reason) {
        User user = findSomeoneElse(id, "You cannot deactivate your own account");
        checkActive(user, "This user is already inactive");
        UserDetailResponseDto before = toDetail(user);
        user.setStatus(UserStatus.INACTIVE);
        authService.endSessions(user);
        return audited(AuditAction.DEACTIVATE, user, before, reason);
    }

    @Override
    @Transactional
    public UserDetailResponseDto reactivate(Long id, String reason) {
        User user = find(id);
        if (user.getStatus() == UserStatus.ACTIVE) {
            throw new BusinessRuleException("This user is already active");
        }
        UserDetailResponseDto before = toDetail(user);
        user.setStatus(UserStatus.ACTIVE);
        return audited(AuditAction.REACTIVATE, user, before, reason);
    }

    @Override
    @Transactional
    public TemporaryPasswordResponseDto resetPassword(Long id, String reason) {
        User user = findSomeoneElse(id, "Use Change password to change your own password");
        checkActive(user, "Reactivate this user before resetting their password");
        UserDetailResponseDto before = toDetail(user);
        String password = setTemporaryPassword(user);
        authService.endSessions(user);
        return new TemporaryPasswordResponseDto(audited(AuditAction.RESET_PASSWORD, user, before, reason), password);
    }

    private User find(Long id) {
        return userRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private User findSomeoneElse(Long id, String messageIfSelf) {
        if (SecurityUtil.requireUser().id().equals(id)) {
            throw new BusinessRuleException(messageIfSelf);
        }
        return find(id);
    }

    private static void checkActive(User user, String messageIfNot) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessRuleException(messageIfNot);
        }
    }

    private String setTemporaryPassword(User user) {
        String password = TemporaryPasswordGenerator.generate();
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(true);
        return password;
    }

    private void apply(UserRequestDto request, User user) {
        String email = request.getEmail().toLowerCase(Locale.ROOT);
        String nic = request.getNic() == null || request.getNic().isBlank()
                ? null : request.getNic().trim().toUpperCase(Locale.ROOT);
        if (nic == null && user.getRole() == Role.POLICYHOLDER) {
            throw new InvalidFieldException("nic", "Enter the policyholder's NIC");
        }
        if (usedBySomeoneElse(userRepo.findByEmail(email), user)) {
            throw new DuplicateResourceException("email", "Another user already has this email");
        }
        if (nic != null && usedBySomeoneElse(userRepo.findByNic(nic), user)) {
            throw new DuplicateResourceException("nic", "Another user already has this NIC");
        }
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setNic(nic);
        user.setPhone(COUNTRY_CODE + request.getPhone().trim().substring(1));
    }

    private static boolean usedBySomeoneElse(Optional<User> found, User user) {
        return found.filter(other -> !other.getId().equals(user.getId())).isPresent();
    }

    private UserDetailResponseDto audited(AuditAction action, User user, UserDetailResponseDto before, String reason) {
        UserDetailResponseDto after = toDetail(user);
        auditService.log(action, ENTITY, user.getId(), before, after, reason.trim());
        return after;
    }

    private UserDetailResponseDto toDetail(User user) {
        UserDetailResponseDto dto = modelMapper.map(user, UserDetailResponseDto.class);
        if (user.getPhone() != null) {
            dto.setPhone(user.getPhone().replace(COUNTRY_CODE, "0"));
        }
        return dto;
    }

    private UserSummaryResponseDto toSummary(User user) {
        UserSummaryResponseDto dto = modelMapper.map(user, UserSummaryResponseDto.class);
        dto.setNic(PiiMasker.mask(user.getNic()));
        return dto;
    }
}
