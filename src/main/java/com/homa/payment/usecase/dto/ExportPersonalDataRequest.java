package com.homa.payment.usecase.dto;

/** {@code account} is the Google or Apple account the customer paid with: Payment knows customers by it. */
public record ExportPersonalDataRequest(String account) {}
