package lk.acpt.clamEase_Backend.dto;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/** Standard success envelope. */
public record ApiResponse<T>(boolean success, String message, T data, OffsetDateTime timestamp) {

    public static <T> ApiResponse<T> of(String message, T data) {
        return new ApiResponse<>(true, message, data, OffsetDateTime.now(ZoneId.of("Asia/Colombo")));
    }
}
