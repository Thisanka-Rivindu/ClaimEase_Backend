package lk.acpt.clamEase_Backend.service;

import lk.acpt.clamEase_Backend.dto.PageResponse;
import lk.acpt.clamEase_Backend.dto.request.UserCreateRequestDto;
import lk.acpt.clamEase_Backend.dto.request.UserUpdateRequestDto;
import lk.acpt.clamEase_Backend.dto.response.TemporaryPasswordResponseDto;
import lk.acpt.clamEase_Backend.dto.response.UserDetailResponseDto;
import lk.acpt.clamEase_Backend.dto.response.UserSummaryResponseDto;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import org.springframework.data.domain.Pageable;

public interface UserService {

    /** Matches part of the name or email, or a whole NIC. */
    PageResponse<UserSummaryResponseDto> search(Role role, UserStatus status, String search, Pageable pageable);

    UserDetailResponseDto get(Long id);

    /** Adds a user with a temporary password, which they must change when they first log in. */
    TemporaryPasswordResponseDto create(UserCreateRequestDto request);

    UserDetailResponseDto update(Long id, UserUpdateRequestDto request);

    /** Also logs the user out everywhere. */
    UserDetailResponseDto deactivate(Long id, String reason);

    /** The user logs in with the password they had before. */
    UserDetailResponseDto reactivate(Long id, String reason);

    /** Gives the user a new temporary password and logs them out everywhere. */
    TemporaryPasswordResponseDto resetPassword(Long id, String reason);
}
