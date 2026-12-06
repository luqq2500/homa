package com.homa.customer.usecase.dto;

public record PhoneVerificationRequest(String customerId, String code) {}
