package lk.acpt.clamEase_Backend.dto.request;

import jakarta.validation.constraints.NotNull;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class UserCreateRequestDto extends UserRequestDto {

    /** Cannot be changed later. */
    @NotNull(message = "Choose the role")
    private Role role;
}
