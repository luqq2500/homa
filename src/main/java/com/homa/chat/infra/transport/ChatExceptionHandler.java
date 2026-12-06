package com.homa.chat.infra.transport;

import com.homa.chat.domain.exception.ChatRuleViolation;
import com.homa.chat.infra.security.SupportAccessDenied;
import com.homa.chat.usecase.exception.ChatNotFound;
import com.homa.chat.usecase.exception.CustomerNotRegistered;
import com.homa.chat.usecase.exception.PhotoNotUploaded;
import com.homa.chat.usecase.exception.ProviderNotFound;
import com.homa.shared.persistence.ConcurrentChange;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns what the Chat context's API throws into an HTTP status and a message a person can read. */
@RestControllerAdvice(basePackages = "com.homa.chat")
public class ChatExceptionHandler {

    public record Problem(String message) {}

    @ExceptionHandler({ChatNotFound.class, ProviderNotFound.class})
    ResponseEntity<Problem> notFound(RuntimeException e) {
        return reply(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler({CustomerNotRegistered.class, SupportAccessDenied.class})
    ResponseEntity<Problem> forbidden(RuntimeException e) {
        return reply(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler({ChatRuleViolation.class, PhotoNotUploaded.class})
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
