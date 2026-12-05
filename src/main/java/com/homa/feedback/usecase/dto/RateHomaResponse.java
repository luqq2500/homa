package com.homa.feedback.usecase.dto;

/** {@code party} is CUSTOMER or PROVIDER, whichever side of the reservation rated. */
public record RateHomaResponse(String reservationId, String party, int stars) {}
