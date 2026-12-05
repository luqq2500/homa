package com.homa.reservation.usecase.dto;

/** The reservation after it was cancelled, what the customer pays the provider, and what they get back, in sen. */
public record CancelReservationResponse(String status, long customerPaysSen, long customerRefundSen) {}
