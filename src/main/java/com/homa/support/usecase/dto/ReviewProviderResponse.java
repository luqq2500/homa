package com.homa.support.usecase.dto;

import java.time.Instant;
import java.util.List;

/** What Support sees of a provider before suspending it. {@code kind} of an incident is CANCELLATION or NO_SHOW. */
public record ReviewProviderResponse(
        String providerId, boolean suspended, int cancellations, int noShows, List<Incident> incidents) {

    public record Incident(String kind, String reservationId, Instant at) {}
}
