package com.homa.support.infra.transport;

import com.homa.shared.persistence.ConcurrentChange;
import com.homa.support.domain.exception.SupportRuleViolation;
import com.homa.support.infra.security.SupportAccessDenied;
import com.homa.support.usecase.exception.PhotoNotUploaded;
import com.homa.support.usecase.exception.ProviderAlreadySuspended;
import com.homa.support.usecase.exception.ProviderNotFound;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.exception.ReservationNotFound;
import com.homa.support.usecase.exception.SuspensionNotFound;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns what the Support context's API throws into an HTTP status and a message a person can read. */
@RestControllerAdvice(basePackages = "com.homa.support")
public class SupportExceptionHandler {

    public record Problem(String message) {}

    @ExceptionHandler({ReportNotFound.class, ReservationNotFound.class, ProviderNotFound.class, SuspensionNotFound.class})
    ResponseEntity<Problem> notFound(RuntimeException e) {
        return reply(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(SupportAccessDenied.class)
    ResponseEntity<Problem> forbidden(SupportAccessDenied e) {
        return reply(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler({SupportRuleViolation.class, PhotoNotUploaded.class})
    ResponseEntity<Problem> ruleViolated(RuntimeException e) {
        return reply(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Problem> invalid(IllegalArgumentException e) {
        return reply(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler({ProviderAlreadySuspended.class, ConcurrentChange.class})
    ResponseEntity<Problem> conflict(RuntimeException e) {
        String message = e instanceof ConcurrentChange ? "Someone else changed this at the same time. Try again." : e.getMessage();
        return reply(HttpStatus.CONFLICT, message);
    }

    private static ResponseEntity<Problem> reply(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new Problem(message));
    }
}
