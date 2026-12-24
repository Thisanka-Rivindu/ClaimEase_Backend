package lk.acpt.clamEase_Backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lk.acpt.clamEase_Backend.entity.enums.AddOn;
import lk.acpt.clamEase_Backend.entity.enums.CoverType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Data
public class PolicyRequestDto {

    @NotBlank(message = "Enter the policy number")
    @Size(max = 30, message = "Policy number is too long")
    private String policyNumber;

    @NotNull(message = "Choose the policyholder")
    private Long policyholderId;

    @NotNull(message = "Enter the vehicle details")
    @Valid
    private VehicleRequestDto vehicle;

    @NotNull(message = "Choose the cover type")
    private CoverType coverType;

    private Set<@NotNull AddOn> addOns = new HashSet<>();

    @NotNull(message = "Enter the cover amount")
    @Positive(message = "Cover amount must be more than zero")
    @Digits(integer = 13, fraction = 2, message = "Enter an amount with up to 2 decimal places")
    private BigDecimal coverAmountLkr;

    @NotNull(message = "Enter the excess")
    @PositiveOrZero(message = "Excess cannot be negative")
    @Digits(integer = 13, fraction = 2, message = "Enter an amount with up to 2 decimal places")
    private BigDecimal excessLkr;

    @NotNull(message = "Enter the start date")
    private LocalDate validFrom;

    @NotNull(message = "Enter the end date")
    private LocalDate validTo;
}
