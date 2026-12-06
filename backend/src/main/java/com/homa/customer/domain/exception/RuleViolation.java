package com.homa.customer.domain.exception;

/** A business rule of the Customer context was broken. It names the rule, so a refusal can be traced to the Features page. */
public final class RuleViolation extends RuntimeException {

    private final String rule;

    public RuleViolation(String rule, String message) {
        super(rule + ": " + message);
        this.rule = rule;
    }

    public String rule() {
        return rule;
    }
}
