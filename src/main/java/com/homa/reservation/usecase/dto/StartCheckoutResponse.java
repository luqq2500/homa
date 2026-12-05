package com.homa.reservation.usecase.dto;

import java.time.Instant;

/** The checkout to pay: its ID, and the Total in sen (RES-7) the customer pays in Payment. */
public record StartCheckoutResponse(String checkoutId, long totalSen, Instant jobStart, Instant jobEnd) {}
