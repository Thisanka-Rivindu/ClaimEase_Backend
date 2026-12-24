package lk.acpt.clamEase_Backend.entity.enums;

public enum PolicyStatus {
    ACTIVE,
    /** Never stored: worked out from the end date, see Policy.statusOn. */
    EXPIRED,
    CANCELLED
}
