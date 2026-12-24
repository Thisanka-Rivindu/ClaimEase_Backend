package lk.acpt.clamEase_Backend.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lk.acpt.clamEase_Backend.entity.enums.AddOn;
import lk.acpt.clamEase_Backend.entity.enums.CoverType;
import lk.acpt.clamEase_Backend.entity.enums.PolicyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "policies")
public class Policy extends BaseEntity {

    @Column(name = "policy_number", nullable = false, unique = true, length = 30)
    private String policyNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policyholder_id", nullable = false)
    private User policyholder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @Enumerated(EnumType.STRING)
    @Column(name = "cover_type", nullable = false, length = 20)
    private CoverType coverType;

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = "policy_add_ons", joinColumns = @JoinColumn(name = "policy_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "add_on", nullable = false, length = 30)
    @BatchSize(size = 100)
    private Set<AddOn> addOns = new HashSet<>();

    @Column(name = "cover_amount_lkr", nullable = false, precision = 15, scale = 2)
    private BigDecimal coverAmountLkr;

    @Column(name = "excess_lkr", nullable = false, precision = 15, scale = 2)
    private BigDecimal excessLkr;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    /** Last day of cover (inclusive). */
    @Column(name = "valid_to", nullable = false)
    private LocalDate validTo;

    /** Only ACTIVE or CANCELLED. Use statusOn to include expiry. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PolicyStatus status;

    public PolicyStatus statusOn(LocalDate date) {
        return status == PolicyStatus.ACTIVE && validTo.isBefore(date) ? PolicyStatus.EXPIRED : status;
    }
}
