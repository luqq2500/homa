package com.homa.payment.infra.transport;

import com.homa.payment.domain.exception.PaymentRuleViolation;
import com.homa.payment.infra.security.ConfirmationNotSigned;
import com.homa.payment.usecase.exception.PaymentNotFound;
import com.homa.shared.gateway.GatewayFailure;
import com.homa.shared.persistence.ConcurrentChange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tools.jackson.core.JacksonException;

/** Turns what the Payment context's API throws into an HTTP status and a message a person can read. */
@RestControllerAdvice(basePackages = "com.homa.payment")
public class PaymentExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(PaymentExceptionHandler.class);

    public record Problem(String message) {}

    @ExceptionHandler(PaymentNotFound.class)
    ResponseEntity<Problem> notFound(PaymentNotFound e) {
        return reply(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(PaymentRuleViolation.class)
    ResponseEntity<Problem> ruleViolated(PaymentRuleViolation e) {
        return reply(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    @ExceptionHandler(ConfirmationNotSigned.class)
    ResponseEntity<Problem> notSigned(ConfirmationNotSigned e) {
        return reply(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler({IllegalArgumentException.class, JacksonException.class})
    ResponseEntity<Problem> invalid(RuntimeException e) {
        return reply(HttpStatus.BAD_REQUEST, "The request is not what Homa expects. Check what was sent.");
    }

    /** What went wrong stays in the log: it can name hosts and settings that the caller must not see. */
    @ExceptionHandler(GatewayFailure.class)
    ResponseEntity<Problem> serviceUnavailable(GatewayFailure e) {
        LOG.warn("The payment gateway failed: {}", e.getMessage(), e);
        return reply(HttpStatus.BAD_GATEWAY, "A service Homa depends on is not available. Try again in a moment.");
    }

    /** Several changes raced and this one kept losing, even after starting again. */
    @ExceptionHandler(ConcurrentChange.class)
    ResponseEntity<Problem> busy(ConcurrentChange e) {
        return reply(HttpStatus.CONFLICT, "Someone else changed this at the same time. Try again.");
    }

    private static ResponseEntity<Problem> reply(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new Problem(message));
    }
}
