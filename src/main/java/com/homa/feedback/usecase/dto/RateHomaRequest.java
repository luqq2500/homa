package com.homa.feedback.usecase.dto;

/** {@code account} is the Google or Apple account that signed in. The comment is optional. */
public record RateHomaRequest(String account, String reservationId, int stars, String comment) {}
