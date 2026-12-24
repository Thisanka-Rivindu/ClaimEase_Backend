package lk.acpt.clamEase_Backend.exception;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** A field check that annotations cannot express. Looks the same to the client as a failed @Valid. */
public class InvalidFieldException extends ApiException {

    public InvalidFieldException(String field, String message) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields are invalid", Map.of(field, message));
    }
}
