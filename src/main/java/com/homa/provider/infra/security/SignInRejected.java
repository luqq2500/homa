package com.homa.provider.infra.security;

/** The request carries no sign-in token, or one Homa does not accept. */
public final class SignInRejected extends RuntimeException {

    public SignInRejected(String message) {
        super(message);
    }

    public SignInRejected(String message, Throwable cause) {
        super(message, cause);
    }
}
