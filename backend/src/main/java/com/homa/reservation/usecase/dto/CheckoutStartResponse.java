package com.homa.reservation.usecase.dto;

public record CheckoutStartResponse(String checkoutId, com.homa.kernel.Money hoursFee, com.homa.kernel.Money travelFee, com.homa.kernel.Money total, com.homa.kernel.Money baseCancellationFee) {}
