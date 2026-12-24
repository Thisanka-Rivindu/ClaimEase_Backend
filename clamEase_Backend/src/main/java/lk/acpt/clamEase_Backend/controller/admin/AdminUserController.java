package lk.acpt.clamEase_Backend.controller.admin;

import lk.acpt.clamEase_Backend.dto.ApiResponse;
import lk.acpt.clamEase_Backend.dto.PageResponse;
import lk.acpt.clamEase_Backend.dto.response.UserSummaryResponseDto;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
            @RequestParam(defaultValue = "") String search,
            Pageable pageable) {
        return ApiResponse.of("Users", userService.search(role, search, pageable));
    }
}
