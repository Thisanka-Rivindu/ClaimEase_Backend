package lk.acpt.clamEase_Backend.dto.response;

import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A user as shown in lists. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSummaryResponseDto {

    private Long id;
    private String fullName;
    private String email;
    /** Masked except for the last 4 characters. */
    private String nic;
    private Role role;
    private UserStatus status;
}
