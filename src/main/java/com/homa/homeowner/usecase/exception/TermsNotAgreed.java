package com.homa.homeowner.usecase.exception;

/** The homeowner did not agree to the Terms of Service version Homa currently asks for (RES-1). */
public final class TermsNotAgreed extends RuntimeException {

    public TermsNotAgreed(String message) {
        super(message);
    }
}
