package com.homa.reservation.usecase.dto;

/** The reservation after it was withdrawn, and what the customer gets back in sen. */
public record WithdrawReservationResponse(String status, long customerRefundSen) {}
