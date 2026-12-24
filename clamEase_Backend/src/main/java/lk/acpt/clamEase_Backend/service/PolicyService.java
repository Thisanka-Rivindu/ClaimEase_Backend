package lk.acpt.clamEase_Backend.service;

import lk.acpt.clamEase_Backend.dto.PageResponse;
import lk.acpt.clamEase_Backend.dto.request.PolicyRequestDto;
import lk.acpt.clamEase_Backend.dto.request.PolicyUpdateRequestDto;
import lk.acpt.clamEase_Backend.dto.response.PolicyResponseDto;
import lk.acpt.clamEase_Backend.entity.enums.CoverType;
import lk.acpt.clamEase_Backend.entity.enums.PolicyStatus;
import org.springframework.data.domain.Pageable;

public interface PolicyService {

    /** Policyholders get only their own policies. */
    PageResponse<PolicyResponseDto> search(String search, PolicyStatus status, CoverType coverType, Pageable pageable);

    PolicyResponseDto get(Long id);

    PolicyResponseDto create(PolicyRequestDto request);

    PolicyResponseDto update(Long id, PolicyUpdateRequestDto request);

    PolicyResponseDto deactivate(Long id, String reason);
}
