package com.homa.payment.usecase.dto;

public record PaymentConfirmationRequest(String checkoutId, String chargeId, com.homa.kernel.Money amount) {}
