package com.homa.support.usecase.dto;

/**
 * {@code account} is the signed-in Google or Apple account. {@code category} is one of PROVIDER_NO_SHOW,
 * CUSTOMER_NO_SHOW, PROPERTY_DAMAGE, SAFETY_AND_MISCONDUCT and OTHER. {@code photo} and its location are optional.
 */
public record FileReportRequest(
        String account,
        String reservationId,
        String category,
        String description,
        String photo,
        Double latitude,
        Double longitude) {}
