package com.homa.reservation.usecase.dto;

/** The reservation after the provider cancelled it, and what the customer gets back in sen. */
public record ProviderCancelReservationResponse(String status, long customerRefundSen) {}
