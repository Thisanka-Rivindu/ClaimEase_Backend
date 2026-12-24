package lk.acpt.clamEase_Backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDto {

    @ToString.Exclude
    private String accessToken;
    @ToString.Exclude
    private String refreshToken;
    private UserResponseDto user;
}
