package com.homa.support.usecase.dto;

/** {@code noShow} says who did not come, PROVIDER or CUSTOMER. */
public record ConfirmNoShowResponse(String reportId, String reservationId, String noShow) {}
