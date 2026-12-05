package com.homa.shared.security;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Every context's API answers a missing or invalid sign-in the same way: 401 and a message. */
@RestControllerAdvice
public class SignInRejectedHandler {

    @ExceptionHandler(SignInRejected.class)
    ResponseEntity<Map<String, String>> signInRejected(SignInRejected e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", e.getMessage()));
    }
}
