package com.homa.reservation.usecase.dto;

public record CancellationCostResponse(com.homa.kernel.Money refundToCustomer, com.homa.kernel.Money feePaidToProvider) {}
