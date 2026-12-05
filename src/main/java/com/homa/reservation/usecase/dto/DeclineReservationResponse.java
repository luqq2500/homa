package com.homa.reservation.usecase.dto;

/** The reservation after it was declined, and what the customer gets back in sen. */
public record DeclineReservationResponse(String status, long customerRefundSen) {}
