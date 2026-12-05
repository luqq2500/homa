package com.homa.reservation.usecase.dto;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * What a reservation shows its customer and its provider: the booking as it was when the checkout started (RES-9),
 * and where it stands. Money is in sen. {@code acceptanceDeadline} is set only for a reservation that waits for the
 * provider to accept it. {@code afterPhotos} are the keys of the photos a job was marked Completed with, and empty until
 * then.
 */
public record ViewReservationResponse(
        String reservationId,
        String status,
        String customerId,
        String providerId,
        Set<String> jobs,
        Instant jobStart,
        Instant jobEnd,
        int helpers,
        String address,
        String city,
        String arrivalNote,
        long totalSen,
        Instant requestedAt,
        Instant acceptanceDeadline,
        List<String> afterPhotos) {}
