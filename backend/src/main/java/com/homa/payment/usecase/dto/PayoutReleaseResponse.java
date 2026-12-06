package com.homa.payment.usecase.dto;

public record PayoutReleaseResponse(int paid, int retryPending) {}
