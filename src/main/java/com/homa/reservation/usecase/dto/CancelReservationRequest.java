package com.homa.reservation.usecase.dto;

/** A customer cancels a Reserved reservation (CHANGE-4 to CHANGE-6). {@code account} is the customer's signed-in account. */
public record CancelReservationRequest(String account, String reservationId) {}
