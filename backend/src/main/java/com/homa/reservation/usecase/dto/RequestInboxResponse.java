package com.homa.reservation.usecase.dto;

public record RequestInboxResponse(java.util.List<RequestInboxResponse.Item> requests) {

    public record Item(
            String reservationId,
            String customerName,
            String city,
            java.time.Instant jobStart,
            java.time.Instant jobEnd,
            int helpers,
            java.util.Set<String> jobs,
            com.homa.kernel.Money total,
            java.time.Instant acceptBy) {}
}
