package com.homa.reservation.usecase.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

/**
 * A customer starts a checkout (RES-3): some of the provider's jobs, the date and start time in Malaysian time, the
 * hours as minutes in 15-minute steps, and how many helpers. The address is the one on the customer's profile.
 * {@code account} is the Google or Apple account that signed in.
 */
public record StartCheckoutRequest(
        String account,
        String providerId,
        Set<String> jobs,
        LocalDate date,
        LocalTime startTime,
        long minutes,
        int helpers) {}
