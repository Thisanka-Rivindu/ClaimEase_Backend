package lk.acpt.clamEase_Backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class PolicyUpdateRequestDto extends PolicyRequestDto {

    @NotBlank(message = "Enter the reason for this change")
    @Size(max = 1000, message = "Reason is too long")
    private String reason;
}
