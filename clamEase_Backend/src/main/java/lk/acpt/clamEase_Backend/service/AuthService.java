package lk.acpt.clamEase_Backend.service;

import lk.acpt.clamEase_Backend.dto.request.ChangePasswordRequestDto;
import lk.acpt.clamEase_Backend.dto.request.LoginRequestDto;
import lk.acpt.clamEase_Backend.dto.response.AuthResponseDto;
import lk.acpt.clamEase_Backend.entity.User;

public interface AuthService {

    AuthResponseDto login(LoginRequestDto request);

    /** Swaps a refresh token for a new pair. Each refresh token works once. */
    AuthResponseDto refresh(String refreshToken);

    void logout(String refreshToken);

    /** Changes the current user's password, ends their other sessions and starts a new one. */
    AuthResponseDto changePassword(ChangePasswordRequestDto request);

    /** Logs the user out everywhere, at once. Call it inside a transaction. */
    void endSessions(User user);
}
