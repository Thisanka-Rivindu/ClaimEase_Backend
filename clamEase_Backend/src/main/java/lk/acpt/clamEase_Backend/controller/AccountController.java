package lk.acpt.clamEase_Backend.controller;

import jakarta.validation.Valid;
import lk.acpt.clamEase_Backend.dto.ApiResponse;
import lk.acpt.clamEase_Backend.dto.request.ChangePasswordRequestDto;
import lk.acpt.clamEase_Backend.dto.response.AuthResponseDto;
import lk.acpt.clamEase_Backend.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What any logged-in user can do with their own account. */
@RestController
@RequestMapping("/api/v1/account")
@RequiredArgsConstructor
public class AccountController {

    private final AuthService authService;

    @PostMapping("/change-password")
    public ApiResponse<AuthResponseDto> changePassword(@Valid @RequestBody ChangePasswordRequestDto request) {
        return ApiResponse.of("Password changed", authService.changePassword(request));
    }
}
