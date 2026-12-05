package com.homa.reservation.usecase.dto;

/** A customer withdraws a Requested reservation (CHANGE-2). {@code account} is the customer's signed-in account. */
public record WithdrawReservationRequest(String account, String reservationId) {}
