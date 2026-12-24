package lk.acpt.clamEase_Backend.entity.enums;

public enum Role {
    POLICYHOLDER,
    ASSESSOR,
    GARAGE,
    OFFICER,
    MANAGER,
    ADMIN;

    /** Spring Security authority name, e.g. ROLE_OFFICER. */
    public String authority() {
        return "ROLE_" + name();
    }
}
