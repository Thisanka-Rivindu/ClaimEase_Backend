package lk.acpt.clamEase_Backend.controller.admin;

import jakarta.validation.Valid;
import lk.acpt.clamEase_Backend.dto.ApiResponse;
import lk.acpt.clamEase_Backend.dto.PageResponse;
import lk.acpt.clamEase_Backend.dto.request.ReasonRequestDto;
import lk.acpt.clamEase_Backend.dto.request.UserCreateRequestDto;
import lk.acpt.clamEase_Backend.dto.request.UserUpdateRequestDto;
import lk.acpt.clamEase_Backend.dto.response.TemporaryPasswordResponseDto;
import lk.acpt.clamEase_Backend.dto.response.UserDetailResponseDto;
import lk.acpt.clamEase_Backend.dto.response.UserSummaryResponseDto;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import lk.acpt.clamEase_Backend.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;

    @GetMapping
    public ApiResponse<PageResponse<UserSummaryResponseDto>> search(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(defaultValue = "") String search,
            Pageable pageable) {
        return ApiResponse.of("Users", userService.search(role, status, search, pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<UserDetailResponseDto> get(@PathVariable Long id) {
        return ApiResponse.of("User", userService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TemporaryPasswordResponseDto> create(@Valid @RequestBody UserCreateRequestDto request) {
        return ApiResponse.of("User added", userService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<UserDetailResponseDto> update(@PathVariable Long id,
                                                     @Valid @RequestBody UserUpdateRequestDto request) {
        return ApiResponse.of("User updated", userService.update(id, request));
    }

    @PostMapping("/{id}/deactivate")
    public ApiResponse<UserDetailResponseDto> deactivate(@PathVariable Long id,
                                                         @Valid @RequestBody ReasonRequestDto request) {
        return ApiResponse.of("User deactivated", userService.deactivate(id, request.getReason()));
    }

    @PostMapping("/{id}/reactivate")
    public ApiResponse<UserDetailResponseDto> reactivate(@PathVariable Long id,
                                                         @Valid @RequestBody ReasonRequestDto request) {
        return ApiResponse.of("User reactivated", userService.reactivate(id, request.getReason()));
    }

    @PostMapping("/{id}/reset-password")
    public ApiResponse<TemporaryPasswordResponseDto> resetPassword(@PathVariable Long id,
                                                                   @Valid @RequestBody ReasonRequestDto request) {
        return ApiResponse.of("Password reset", userService.resetPassword(id, request.getReason()));
    }
}
