package lk.acpt.clamEase_Backend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

/** The details an admin can both set and change. */
@Data
public class UserRequestDto {

    @NotBlank(message = "Enter the full name")
    @Size(max = 150, message = "Name is too long")
    private String fullName;

    @NotBlank(message = "Enter the email")
    @Email(message = "Enter a valid email")
    @Size(max = 150, message = "Email is too long")
    private String email;

    /** Needed for policyholders only, which the service checks. */
    @Pattern(regexp = "\\s*(\\d{9}[vVxX]|\\d{12})?\\s*", message = "Use 9 digits and V or X, or 12 digits")
    @ToString.Exclude
    private String nic;

    @NotBlank(message = "Enter the mobile number")
    @Pattern(regexp = "\\s*(07\\d{8})?\\s*", message = "Use a format like 0771234567")
    @ToString.Exclude
    private String phone;

    /** Trimmed first, because @Email refuses the spaces that come with pasted text. */
    public void setEmail(String email) {
        this.email = email == null ? null : email.trim();
    }
}
