package lk.acpt.clamEase_Backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequestDto {

    /** Email or NIC. */
    @NotBlank(message = "Enter your email or NIC")
    @Size(max = 150, message = "Email or NIC is too long")
    private String identifier;

    @NotBlank(message = "Enter your password")
    @Size(max = 72, message = "Password is too long")
    @ToString.Exclude
    private String password;
}
