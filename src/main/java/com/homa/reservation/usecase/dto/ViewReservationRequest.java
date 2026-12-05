package com.homa.reservation.usecase.dto;

/** The customer or the provider of a reservation looks at it. {@code account} is their signed-in account. */
public record ViewReservationRequest(String account, String reservationId) {}
