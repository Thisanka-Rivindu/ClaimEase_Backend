package lk.acpt.clamEase_Backend.controller;

import jakarta.validation.Valid;
import lk.acpt.clamEase_Backend.dto.ApiResponse;
import lk.acpt.clamEase_Backend.dto.PageResponse;
import lk.acpt.clamEase_Backend.dto.request.PolicyRequestDto;
import lk.acpt.clamEase_Backend.dto.request.PolicyUpdateRequestDto;
import lk.acpt.clamEase_Backend.dto.request.ReasonRequestDto;
import lk.acpt.clamEase_Backend.dto.response.PolicyImportResponseDto;
import lk.acpt.clamEase_Backend.dto.response.PolicyResponseDto;
import lk.acpt.clamEase_Backend.entity.enums.CoverType;
import lk.acpt.clamEase_Backend.entity.enums.PolicyStatus;
import lk.acpt.clamEase_Backend.service.PolicyImportService;
import lk.acpt.clamEase_Backend.service.PolicyService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/policies")
@RequiredArgsConstructor
public class PolicyController {

    private static final String CAN_READ = "hasAnyRole('POLICYHOLDER', 'OFFICER', 'MANAGER', 'ADMIN')";
    private static final String CAN_CHANGE = "hasRole('ADMIN')";

    private final PolicyService policyService;
    private final PolicyImportService policyImportService;

    @GetMapping
    @PreAuthorize(CAN_READ)
    public ApiResponse<PageResponse<PolicyResponseDto>> search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) PolicyStatus status,
            @RequestParam(required = false) CoverType coverType,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.of("Policies", policyService.search(search, status, coverType, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize(CAN_READ)
    public ApiResponse<PolicyResponseDto> get(@PathVariable Long id) {
        return ApiResponse.of("Policy", policyService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CAN_CHANGE)
    public ApiResponse<PolicyResponseDto> create(@Valid @RequestBody PolicyRequestDto request) {
        return ApiResponse.of("Policy created", policyService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize(CAN_CHANGE)
    public ApiResponse<PolicyResponseDto> update(@PathVariable Long id,
                                                 @Valid @RequestBody PolicyUpdateRequestDto request) {
        return ApiResponse.of("Policy updated", policyService.update(id, request));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(CAN_CHANGE)
    public ApiResponse<PolicyResponseDto> deactivate(@PathVariable Long id,
                                                     @Valid @RequestBody ReasonRequestDto request) {
        return ApiResponse.of("Policy deactivated", policyService.deactivate(id, request.getReason()));
    }

    @PostMapping("/import")
    @PreAuthorize(CAN_CHANGE)
    public ApiResponse<PolicyImportResponseDto> importCsv(@RequestPart("file") MultipartFile file) {
        PolicyImportResponseDto result = policyImportService.importCsv(file);
        String message = result.errors().isEmpty()
                ? result.imported() + " policies imported"
                : "Nothing was imported. Fix the rows listed and upload the file again.";
        return ApiResponse.of(message, result);
    }
}
