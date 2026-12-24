package lk.acpt.clamEase_Backend.controller;

import jakarta.validation.Valid;
import lk.acpt.clamEase_Backend.dto.ApiResponse;
import lk.acpt.clamEase_Backend.dto.request.LoginRequestDto;
import lk.acpt.clamEase_Backend.dto.request.RefreshTokenRequestDto;
import lk.acpt.clamEase_Backend.dto.response.AuthResponseDto;
import lk.acpt.clamEase_Backend.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<AuthResponseDto> login(@Valid @RequestBody LoginRequestDto request) {
        return ApiResponse.of("Logged in", authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponseDto> refresh(@Valid @RequestBody RefreshTokenRequestDto request) {
        return ApiResponse.of("Session refreshed", authService.refresh(request.getRefreshToken()));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody RefreshTokenRequestDto request) {
        authService.logout(request.getRefreshToken());
        return ApiResponse.of("Logged out", null);
    }
}
