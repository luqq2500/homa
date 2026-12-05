package com.homa.payment.usecase.port.out;

/** A payment the customer can make: the page where they make it. */
public record PaymentSession(String paymentUrl) {}
