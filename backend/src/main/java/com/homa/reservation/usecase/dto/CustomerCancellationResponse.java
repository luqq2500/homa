package com.homa.reservation.usecase.dto;

public record CustomerCancellationResponse(com.homa.kernel.Money refundToCustomer, com.homa.kernel.Money feePaidToProvider) {}
