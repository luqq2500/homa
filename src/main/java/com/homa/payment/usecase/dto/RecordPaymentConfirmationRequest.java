package com.homa.payment.usecase.dto;

import java.time.Instant;

/** The payment provider confirmed the payment {@code paymentReference} of a checkout at {@code confirmedAt}. */
public record RecordPaymentConfirmationRequest(String paymentReference, String checkoutId, Instant confirmedAt) {}
