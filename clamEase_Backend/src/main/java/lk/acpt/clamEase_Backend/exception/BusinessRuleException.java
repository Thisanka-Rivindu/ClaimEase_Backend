package lk.acpt.clamEase_Backend.exception;

import org.springframework.http.HttpStatus;

public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String message) {
        super(HttpStatus.valueOf(422), "BUSINESS_RULE_VIOLATION", message);
    }
}
