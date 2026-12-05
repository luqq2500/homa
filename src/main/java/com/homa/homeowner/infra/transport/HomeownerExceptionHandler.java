package com.homa.homeowner.infra.transport;

import com.homa.homeowner.usecase.exception.HomeownerAlreadyRegistered;
import com.homa.homeowner.usecase.exception.TermsNotAgreed;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns what the Homeowner context's API throws into an HTTP status and a message a person can read. */
@RestControllerAdvice(basePackages = "com.homa.homeowner")
public class HomeownerExceptionHandler {

    public record Problem(String message) {}

    @ExceptionHandler(HomeownerAlreadyRegistered.class)
    ResponseEntity<Problem> conflict(HomeownerAlreadyRegistered e) {
        return reply(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(TermsNotAgreed.class)
    ResponseEntity<Problem> termsNotAgreed(TermsNotAgreed e) {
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
