package com.homa.reservation.domain;

import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.RuleViolation;
import java.util.ArrayList;
import java.util.List;

/** A customer's Requested and Reserved reservations: no two may have job times that overlap (RES-9). */
public record CustomerSchedule(String customerId, List<Booked> booked) {

    public record Booked(String reservationId, TimeInterval jobTime) {}

    public CustomerSchedule {
        booked = List.copyOf(booked);
    }

    public static CustomerSchedule of(String customerId) {
        return new CustomerSchedule(customerId, List.of());
    }

    public boolean isFree(TimeInterval jobTime) {
        return booked.stream().noneMatch(b -> b.jobTime().overlaps(jobTime));
    }

    public void requireFree(TimeInterval jobTime) {
        if (!isFree(jobTime)) {
            throw new RuleViolation("RES-9", "The customer already has a Requested or Reserved reservation at that time");
        }
    }

    public CustomerSchedule add(String reservationId, TimeInterval jobTime) {
        requireFree(jobTime);
        List<Booked> next = new ArrayList<>(booked);
        next.add(new Booked(reservationId, jobTime));
        return new CustomerSchedule(customerId, next);
    }

    /** A withdrawn, declined, expired, cancelled or completed reservation no longer takes the customer's time. */
    public CustomerSchedule remove(String reservationId) {
        return new CustomerSchedule(customerId, booked.stream().filter(b -> !b.reservationId().equals(reservationId)).toList());
    }
}
