package lk.acpt.clamEase_Backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** For actions that need only a reason, which is kept in the audit log. */
@Data
public class ReasonRequestDto {

    @NotBlank(message = "Enter a reason")
    @Size(max = 1000, message = "Reason is too long")
    private String reason;
}
