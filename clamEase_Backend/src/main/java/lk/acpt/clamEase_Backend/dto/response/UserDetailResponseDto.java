package lk.acpt.clamEase_Backend.dto.response;

import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lombok.Data;
import lombok.ToString;

import java.time.LocalDateTime;

/** One user in full, for admins and the audit log. */
@Data
public class UserDetailResponseDto {

    private Long id;
    private String fullName;
    private String email;
    @ToString.Exclude
    private String nic;
    /** As typed by people: 07XXXXXXXX. */
    @ToString.Exclude
    private String phone;
    private Role role;
    private UserStatus status;
    private boolean mustChangePassword;
    private LocalDateTime lastLoginAt;
}
