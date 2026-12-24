package lk.acpt.clamEase_Backend.service;

import lk.acpt.clamEase_Backend.dto.request.LoginRequestDto;
import lk.acpt.clamEase_Backend.dto.response.AuthResponseDto;

public interface AuthService {

    AuthResponseDto login(LoginRequestDto request);

    /** Swaps a refresh token for a new pair. Each refresh token works once. */
    AuthResponseDto refresh(String refreshToken);

    void logout(String refreshToken);
}
