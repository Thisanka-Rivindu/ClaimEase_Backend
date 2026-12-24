package lk.acpt.clamEase_Backend.service.impl;

import lk.acpt.clamEase_Backend.dto.request.ChangePasswordRequestDto;
import lk.acpt.clamEase_Backend.dto.request.LoginRequestDto;
import lk.acpt.clamEase_Backend.dto.response.AuthResponseDto;
import lk.acpt.clamEase_Backend.dto.response.UserResponseDto;
import lk.acpt.clamEase_Backend.entity.RefreshToken;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.AuditAction;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lk.acpt.clamEase_Backend.exception.InvalidFieldException;
import lk.acpt.clamEase_Backend.exception.UnauthorizedException;
import lk.acpt.clamEase_Backend.repo.RefreshTokenRepo;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import lk.acpt.clamEase_Backend.security.JwtUtil;
import lk.acpt.clamEase_Backend.security.SecurityUtil;
import lk.acpt.clamEase_Backend.service.AuditService;
import lk.acpt.clamEase_Backend.service.AuthService;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

@Service
public class AuthServiceImpl implements AuthService {

    private static final int REFRESH_TOKEN_BYTES = 32;
    /** BCrypt cannot take more. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepo userRepo;
    private final RefreshTokenRepo refreshTokenRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final JwtUtil jwtUtil;
    private final ModelMapper modelMapper;
    private final Clock clock;
    private final long refreshTokenDays;
    private final SecureRandom random = new SecureRandom();
    /** Checked when the user is unknown, so response time does not reveal which accounts exist. */
    private final String dummyHash;

    public AuthServiceImpl(UserRepo userRepo, RefreshTokenRepo refreshTokenRepo, PasswordEncoder passwordEncoder,
                           AuditService auditService, JwtUtil jwtUtil, ModelMapper modelMapper, Clock clock,
                           @Value("${app.jwt.refresh-token-days}") long refreshTokenDays) {
        this.userRepo = userRepo;
        this.refreshTokenRepo = refreshTokenRepo;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.jwtUtil = jwtUtil;
        this.modelMapper = modelMapper;
        this.clock = clock;
        this.refreshTokenDays = refreshTokenDays;
        this.dummyHash = passwordEncoder.encode("no-such-user");
    }

    @Override
    @Transactional
    public AuthResponseDto login(LoginRequestDto request) {
        Optional<User> found = findByEmailOrNic(request.getIdentifier().trim());
        String hash = found.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.getPassword(), hash);

        User user = found.filter(u -> passwordMatches && isActive(u))
                .orElseThrow(() -> new UnauthorizedException("Invalid login details"));
        user.setLastLoginAt(LocalDateTime.now(clock));
        auditService.logLogin(user);
        return issueTokens(user);
    }

    @Override
    @Transactional
    public AuthResponseDto refresh(String refreshToken) {
        String hash = sha256(refreshToken);
        RefreshToken stored = refreshTokenRepo.findByTokenHash(hash)
                .filter(t -> t.getExpiresAt().isAfter(LocalDateTime.now(clock)))
                .filter(t -> isActive(t.getUser()))
                .orElseThrow(AuthServiceImpl::sessionExpired);
        if (refreshTokenRepo.revokeIfActive(hash) == 0) {
            throw sessionExpired();
        }
        return issueTokens(stored.getUser());
    }

    @Override
    @Transactional
    public void logout(String refreshToken) {
        refreshTokenRepo.revokeIfActive(sha256(refreshToken));
    }

    @Override
    @Transactional
    public AuthResponseDto changePassword(ChangePasswordRequestDto request) {
        User user = userRepo.findById(SecurityUtil.requireUser().id()).orElseThrow(AuthServiceImpl::sessionExpired);
        String newPassword = request.getNewPassword();
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new InvalidFieldException("currentPassword", "This is not your current password");
        }
        if (newPassword.equals(request.getCurrentPassword())) {
            throw new InvalidFieldException("newPassword", "Choose a password you are not using now");
        }
        // Some letters, such as Sinhala ones, take more than one byte
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new InvalidFieldException("newPassword", "Password is too long");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        endSessions(user);
        auditService.log(AuditAction.CHANGE_PASSWORD, "User", user.getId(), null, null, null);
        return issueTokens(user);
    }

    @Override
    @Transactional
    public void endSessions(User user) {
        // Tokens store whole seconds, so a new token from this same second must still pass
        user.setSessionsValidFrom(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        refreshTokenRepo.revokeAllOf(user.getId());
    }

    private Optional<User> findByEmailOrNic(String identifier) {
        return identifier.contains("@")
                ? userRepo.findByEmail(identifier.toLowerCase(Locale.ROOT))
                : userRepo.findByNic(identifier.toUpperCase(Locale.ROOT));
    }

    private AuthResponseDto issueTokens(User user) {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        random.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        refreshTokenRepo.save(RefreshToken.builder()
                .user(user)
                .tokenHash(sha256(refreshToken))
                .expiresAt(LocalDateTime.now(clock).plusDays(refreshTokenDays))
                .build());

        return AuthResponseDto.builder()
                .accessToken(jwtUtil.generateAccessToken(user.getId(), user.getRole()))
                .refreshToken(refreshToken)
                .user(modelMapper.map(user, UserResponseDto.class))
                .build();
    }

    private static boolean isActive(User user) {
        return user.getStatus() == UserStatus.ACTIVE;
    }

    private static UnauthorizedException sessionExpired() {
        return new UnauthorizedException("Your session has expired. Please log in again.");
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
