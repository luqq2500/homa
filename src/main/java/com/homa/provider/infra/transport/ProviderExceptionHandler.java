package com.homa.provider.infra.transport;

import com.homa.provider.domain.exception.ProviderRuleViolation;
import com.homa.provider.infra.security.SupportAccessDenied;
import com.homa.shared.gateway.GatewayFailure;
import com.homa.provider.usecase.exception.CalendarUnavailable;
import com.homa.provider.usecase.exception.OfferingNotSet;
import com.homa.provider.usecase.exception.PersonNotFound;
import com.homa.provider.usecase.exception.PhotoNotUploaded;
import com.homa.provider.usecase.exception.ProviderAlreadyOpened;
import com.homa.provider.usecase.exception.ProviderNotFound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns what the Provider context's API throws into an HTTP status and a message a person can read. */
@RestControllerAdvice(basePackages = "com.homa.provider")
public class ProviderExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ProviderExceptionHandler.class);

    public record Problem(String message) {}

    @ExceptionHandler(SupportAccessDenied.class)
    ResponseEntity<Problem> supportAccessDenied(SupportAccessDenied e) {
        return reply(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler({ProviderNotFound.class, PersonNotFound.class})
    ResponseEntity<Problem> notFound(RuntimeException e) {
        return reply(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler({ProviderAlreadyOpened.class, OfferingNotSet.class})
    ResponseEntity<Problem> conflict(RuntimeException e) {
        return reply(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler({ProviderRuleViolation.class, PhotoNotUploaded.class})
    ResponseEntity<Problem> ruleViolated(RuntimeException e) {
        return reply(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Problem> invalid(IllegalArgumentException e) {
        return reply(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /** What went wrong stays in the log: it can name hosts and settings that the caller must not see. */
    @ExceptionHandler({GatewayFailure.class, CalendarUnavailable.class})
    ResponseEntity<Problem> serviceUnavailable(RuntimeException e) {
        LOG.warn("An external service failed: {}", e.getMessage(), e);
        return reply(HttpStatus.BAD_GATEWAY, "A service Homa depends on is not available. Try again in a moment.");
    }

    private static ResponseEntity<Problem> reply(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new Problem(message));
    }
}
