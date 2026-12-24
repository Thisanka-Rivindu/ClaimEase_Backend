package lk.acpt.clamEase_Backend.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.Map;

/** Base for errors that are shown to the client with a fixed HTTP status and error code. */
@Getter
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    /** Field name to message, or null when the error is not about a field. */
    private final Map<String, String> errors;

    protected ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null);
    }

    protected ApiException(HttpStatus status, String code, String message, Map<String, String> errors) {
        super(message);
        this.status = status;
        this.code = code;
        this.errors = errors;
    }
}
