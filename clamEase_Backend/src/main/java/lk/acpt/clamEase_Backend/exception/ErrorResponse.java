package lk.acpt.clamEase_Backend.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;

/** Standard error body. The frontend relies on this exact shape. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(boolean success, int status, String error, String message,
                            Map<String, String> errors, String path, OffsetDateTime timestamp) {

    public static ErrorResponse of(HttpStatus status, String code, String message, String path) {
        return of(status, code, message, null, path);
    }

    public static ErrorResponse of(HttpStatus status, String code, String message,
                                   Map<String, String> errors, String path) {
        return new ErrorResponse(false, status.value(), code, message, errors, path,
                OffsetDateTime.now(ZoneId.of("Asia/Colombo")));
    }
}
