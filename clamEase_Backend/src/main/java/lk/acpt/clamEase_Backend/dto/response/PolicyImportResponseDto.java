package lk.acpt.clamEase_Backend.dto.response;

import java.util.List;

/** Either every row was imported, or none were and errors says why. */
public record PolicyImportResponseDto(int totalRows, int imported, List<RowError> errors) {

    /** Row numbers match a spreadsheet: the header is row 1. */
    public record RowError(long row, String field, String message) {
    }
}
