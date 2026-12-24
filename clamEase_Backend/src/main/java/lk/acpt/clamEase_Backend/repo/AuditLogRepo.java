package lk.acpt.clamEase_Backend.repo;

import lk.acpt.clamEase_Backend.entity.AuditLog;
import org.springframework.data.repository.Repository;

/** Deliberately offers no update or delete: the audit log is add-only. */
public interface AuditLogRepo extends Repository<AuditLog, Long> {

    AuditLog save(AuditLog auditLog);
}
