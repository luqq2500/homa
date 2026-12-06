package com.homa.reservation.usecase.dto;

public record MyReservationsResponse(java.util.List<MyReservationsResponse.Item> reservations) {

    public record Item(String reservationId, String providerId, String status, java.time.Instant jobStart, java.time.Instant jobEnd, com.homa.kernel.Money total) {}
}
