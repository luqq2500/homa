package com.homa.support.domain.exception;

/** A rule of reports or suspensions was broken. The message says which, in words a customer or a provider can read. */
public class SupportRuleViolation extends RuntimeException {

    public SupportRuleViolation(String message) {
        super(message);
    }
}
