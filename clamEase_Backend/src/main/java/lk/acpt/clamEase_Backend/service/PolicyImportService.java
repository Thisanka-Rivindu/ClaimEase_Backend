package lk.acpt.clamEase_Backend.service;

import lk.acpt.clamEase_Backend.dto.response.PolicyImportResponseDto;
import org.springframework.web.multipart.MultipartFile;

public interface PolicyImportService {

    /** Imports a CSV file. If any row has a problem, nothing is saved and every problem is listed. */
    PolicyImportResponseDto importCsv(MultipartFile file);
}
