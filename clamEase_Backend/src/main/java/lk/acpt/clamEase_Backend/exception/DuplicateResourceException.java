package lk.acpt.clamEase_Backend.exception;

import org.springframework.http.HttpStatus;

import java.util.Map;

public class DuplicateResourceException extends ApiException {

    public DuplicateResourceException(String field, String message) {
        super(HttpStatus.CONFLICT, "DUPLICATE", message, Map.of(field, message));
    }
}
