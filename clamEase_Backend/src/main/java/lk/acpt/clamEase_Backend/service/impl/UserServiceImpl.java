package lk.acpt.clamEase_Backend.service.impl;

import lk.acpt.clamEase_Backend.dto.PageResponse;
import lk.acpt.clamEase_Backend.dto.response.UserSummaryResponseDto;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import lk.acpt.clamEase_Backend.service.UserService;
import lk.acpt.clamEase_Backend.util.PiiMasker;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepo userRepo;
    private final ModelMapper modelMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserSummaryResponseDto> search(Role role, String search, Pageable pageable) {
        Pageable byName = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("fullName", "id"));
        return PageResponse.of(userRepo.search(role, search.trim().toLowerCase(Locale.ROOT), byName)
                .map(this::toSummary));
    }

    private UserSummaryResponseDto toSummary(User user) {
        UserSummaryResponseDto dto = modelMapper.map(user, UserSummaryResponseDto.class);
        dto.setNic(PiiMasker.mask(user.getNic()));
        return dto;
    }
}
