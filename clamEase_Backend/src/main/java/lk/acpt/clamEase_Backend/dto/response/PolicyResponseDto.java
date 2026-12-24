package lk.acpt.clamEase_Backend.dto.response;

import lk.acpt.clamEase_Backend.entity.enums.AddOn;
import lk.acpt.clamEase_Backend.entity.enums.CoverType;
import lk.acpt.clamEase_Backend.entity.enums.PolicyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyResponseDto {

    private Long id;
    private String policyNumber;
    private UserSummaryResponseDto policyholder;
    private VehicleResponseDto vehicle;
    private CoverType coverType;
    private Set<AddOn> addOns;
    private BigDecimal coverAmountLkr;
    private BigDecimal excessLkr;
    private LocalDate validFrom;
    private LocalDate validTo;
    private PolicyStatus status;
}
