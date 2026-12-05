package com.homa.reservation.usecase.dto;

/** A customer asks what cancelling a Reserved reservation costs right now. {@code account} is the customer's signed-in account. */
public record QuoteCancellationRequest(String account, String reservationId) {}
