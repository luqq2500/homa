package com.homa.reservation.infra.transport;

import com.homa.reservation.domain.exception.CannotReserve;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import com.homa.reservation.infra.security.SupportAccessDenied;
import com.homa.reservation.usecase.exception.CustomerNotRegistered;
import com.homa.reservation.usecase.exception.PhotoNotUploaded;
import com.homa.reservation.usecase.exception.ProviderNotFound;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import com.homa.shared.persistence.ConcurrentChange;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns what the Reservation context's API throws into an HTTP status and a message a person can read. */
@RestControllerAdvice(basePackages = "com.homa.reservation")
public class ReservationExceptionHandler {

    public record Problem(String message) {}

    @ExceptionHandler({ProviderNotFound.class, ReservationNotFound.class})
    ResponseEntity<Problem> notFound(RuntimeException e) {
        return reply(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler({CustomerNotRegistered.class, SupportAccessDenied.class})
    ResponseEntity<Problem> forbidden(RuntimeException e) {
        return reply(HttpStatus.FORBIDDEN, e.getMessage());
    }

    /** The time, the customer or the provider cannot take it: the same request may work for another time. */
    @ExceptionHandler(CannotReserve.class)
    ResponseEntity<Problem> cannotReserve(CannotReserve e) {
        return reply(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler({ReservationRuleViolation.class, PhotoNotUploaded.class})
    ResponseEntity<Problem> ruleViolated(RuntimeException e) {
        return reply(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Problem> invalid(IllegalArgumentException e) {
        return reply(HttpStatus.BAD_REQUEST, e.getMessage());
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
