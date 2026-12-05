package com.homa.reservation.usecase.dto;

/** What cancelling would cost the customer right now, and what they would get back, in sen. Nothing is cancelled. */
public record QuoteCancellationResponse(long customerPaysSen, long customerRefundSen) {}
