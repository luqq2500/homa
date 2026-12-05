package com.homa.reservation.usecase.dto;

/** A provider accepts a Requested reservation (RES-15). {@code account} is the provider's signed-in account. */
public record AcceptReservationRequest(String account, String reservationId) {}
