package lk.acpt.clamEase_Backend.service.impl;

import lk.acpt.clamEase_Backend.entity.AuditLog;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.AuditAction;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.repo.AuditLogRepo;
import lk.acpt.clamEase_Backend.security.AuthenticatedUser;
import lk.acpt.clamEase_Backend.security.SecurityUtil;
import lk.acpt.clamEase_Backend.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepo auditLogRepo;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public void log(AuditAction action, String entityType, Long entityId,
                    Object oldValue, Object newValue, String reason) {
        // Empty for background jobs
        AuthenticatedUser user = SecurityUtil.currentUser().orElse(null);
        save(user == null ? null : user.id(), user == null ? null : user.role(),
                action, entityType, entityId, toJson(oldValue), toJson(newValue), reason);
    }

    @Override
    @Transactional
    public void logLogin(User user) {
        save(user.getId(), user.getRole(), AuditAction.LOGIN, "User", user.getId(), null, null, null);
    }

    private void save(Long userId, Role role, AuditAction action, String entityType, Long entityId,
                      String oldValue, String newValue, String reason) {
        auditLogRepo.save(AuditLog.builder()
                .userId(userId).role(role).action(action).entityType(entityType).entityId(entityId)
                .oldValue(oldValue).newValue(newValue).reason(reason).ipAddress(currentIp())
                .build());
    }

    private String toJson(Object value) {
        return value == null ? null : objectMapper.writeValueAsString(value);
    }

    private static String currentIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest().getRemoteAddr() : null;
    }
}
