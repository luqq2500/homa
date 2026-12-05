package com.homa.provider.domain;

/**
 * A MyKad or MyPR number, as twelve digits. It never prints: only Support can read it, through
 * {@link Person#revealNumberTo}, and every view is recorded (SETUP-6).
 */
public record IdentityNumber(String digits) {

    /** What a person who was purged holds in place of their number (Compliance: retention). */
    public static final IdentityNumber REMOVED = new IdentityNumber("000000000000");

    public IdentityNumber {
        if (digits == null || digits.isBlank()) {
            throw new IllegalArgumentException("The MyKad or MyPR number is required");
        }
        digits = digits.replace("-", "").replace(" ", "");
        if (!digits.matches("\\d{12}")) {
            throw new IllegalArgumentException("The MyKad or MyPR number must have 12 digits");
        }
    }

    @Override
    public String toString() {
        return "IdentityNumber[hidden]";
    }
}
