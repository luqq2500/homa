package com.homa.payment.usecase.dto;

public record EarningsResponse(java.util.List<EarningsResponse.Payout> payouts, com.homa.kernel.Money paidInMonth) {

    /** A payout. {@code status} is WAITING, RETRY_PENDING, PAID or WITH_SUPPORT; a waiting one names why in {@code waitingFor} (ERN-2). */
    public record Payout(
            String reservationId,
            String kind,
            com.homa.kernel.Money gross,
            com.homa.kernel.Money fee,
            com.homa.kernel.Money net,
            String status,
            String waitingFor,
            java.time.Instant waitsUntil,
            java.time.Instant paidAt) {}
}
