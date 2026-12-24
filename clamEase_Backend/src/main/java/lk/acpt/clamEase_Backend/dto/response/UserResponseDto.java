package lk.acpt.clamEase_Backend.dto.response;

import lk.acpt.clamEase_Backend.entity.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponseDto {

    private Long id;
    private String fullName;
    private String email;
    private Role role;
    private boolean mustChangePassword;
}
