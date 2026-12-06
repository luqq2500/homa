package com.homa.customer.infra.transport;

import com.homa.customer.infra.security.CustomerAccessDenied;
import com.homa.customer.usecase.exception.CustomerAlreadyRegistered;
import com.homa.customer.usecase.exception.CustomerNotFound;
import com.homa.customer.usecase.exception.PhotoNotUploaded;
import com.homa.customer.usecase.exception.TermsNotAgreed;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns what the Customer context's API throws into an HTTP status and a message a person can read. */
@RestControllerAdvice(basePackages = "com.homa.customer")
public class CustomerExceptionHandler {

    public record Problem(String message) {}

    @ExceptionHandler(CustomerAlreadyRegistered.class)
    ResponseEntity<Problem> conflict(CustomerAlreadyRegistered e) {
        return reply(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(CustomerNotFound.class)
    ResponseEntity<Problem> notFound(CustomerNotFound e) {
        return reply(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(CustomerAccessDenied.class)
    ResponseEntity<Problem> forbidden(CustomerAccessDenied e) {
        return reply(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler({TermsNotAgreed.class, PhotoNotUploaded.class})
    ResponseEntity<Problem> termsNotAgreed(RuntimeException e) {
        return reply(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Problem> invalid(IllegalArgumentException e) {
        return reply(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    private static ResponseEntity<Problem> reply(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new Problem(message));
    }
}
