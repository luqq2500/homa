package com.homa.customer.domain;

/**
 * Homa's privacy notice, in Bahasa Malaysia and in English. It is published under the version of the Terms of Service it
 * goes with, so a customer who agrees to that version of the Terms agrees to this notice (Compliance: privacy notice).
 */
public record PrivacyNotice(String version, String malay, String english) {

    public PrivacyNotice {
        version = required(version, "The privacy notice version is required");
        malay = required(malay, "The privacy notice in Bahasa Malaysia is required");
        english = required(english, "The privacy notice in English is required");
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }
}
