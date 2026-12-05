package com.homa.payment.usecase.dto;

/** Where the customer pays, and what they pay in sen. The payment provider tells Homa when it is confirmed. */
public record PayCheckoutResponse(String paymentUrl, long amountSen) {}
