package lk.acpt.clamEase_Backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.ToString;

/** The only time a temporary password is ever shown. Never log or audit it. */
@Data
@AllArgsConstructor
public class TemporaryPasswordResponseDto {

    private UserDetailResponseDto user;
    @ToString.Exclude
    private String temporaryPassword;
}
