package lk.acpt.clamEase_Backend.service;

import lk.acpt.clamEase_Backend.dto.PageResponse;
import lk.acpt.clamEase_Backend.dto.response.UserSummaryResponseDto;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import org.springframework.data.domain.Pageable;

public interface UserService {

    /** Matches part of the name or email, or a whole NIC. */
    PageResponse<UserSummaryResponseDto> search(Role role, String search, Pageable pageable);
}
