package com.homa.feedback.infra.transport;

import com.homa.feedback.domain.exception.RatingRuleViolation;
import com.homa.feedback.infra.security.FeedbackAccessDenied;
import com.homa.feedback.usecase.exception.ReservationNotFound;
import com.homa.shared.persistence.ConcurrentChange;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns what the Feedback context's API throws into an HTTP status and a message a person can read. */
@RestControllerAdvice(basePackages = "com.homa.feedback")
public class FeedbackExceptionHandler {

    public record Problem(String message) {}

    @ExceptionHandler(ReservationNotFound.class)
    ResponseEntity<Problem> notFound(ReservationNotFound e) {
        return reply(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(FeedbackAccessDenied.class)
    ResponseEntity<Problem> forbidden(FeedbackAccessDenied e) {
        return reply(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler(RatingRuleViolation.class)
    ResponseEntity<Problem> ruleViolated(RatingRuleViolation e) {
        return reply(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    @ExceptionHandler(ConcurrentChange.class)
    ResponseEntity<Problem> conflict(ConcurrentChange e) {
        return reply(HttpStatus.CONFLICT, "Someone else changed this at the same time. Try again.");
    }

    private static ResponseEntity<Problem> reply(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new Problem(message));
    }
}
