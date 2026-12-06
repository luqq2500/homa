package com.homa.payment.usecase.dto;

public record PaymentStartResponse(String paymentReference, com.homa.kernel.Money amount) {}
