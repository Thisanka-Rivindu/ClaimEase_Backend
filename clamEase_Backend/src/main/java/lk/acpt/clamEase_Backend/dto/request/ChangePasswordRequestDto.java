package lk.acpt.clamEase_Backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Data
public class ChangePasswordRequestDto {

    @NotBlank(message = "Enter your current password")
    @Size(max = 72, message = "Password is too long")
    @ToString.Exclude
    private String currentPassword;

    @NotBlank(message = "Enter a new password")
    @Size(min = 8, max = 72, message = "Use 8 to 72 characters")
    @ToString.Exclude
    private String newPassword;
}
