package com.homa.payment.usecase.dto;

/** A customer pays a checkout. {@code account} is the customer's signed-in Google or Apple account. */
public record PayCheckoutRequest(String account, String checkoutId) {}
