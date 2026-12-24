package lk.acpt.clamEase_Backend.service;

import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.AuditAction;

public interface AuditService {

    /**
     * Records an action by the logged-in user, in the caller's transaction.
     *
     * @param oldValue state before, or null for a new record. Pass a DTO, never an entity.
     * @param newValue state after. Pass a DTO, never an entity.
     * @param reason   required for decisions, overrides and admin changes
     */
    void log(AuditAction action, String entityType, Long entityId, Object oldValue, Object newValue, String reason);

    void logLogin(User user);
}
