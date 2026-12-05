package com.homa.feedback.usecase.dto;

import java.time.Instant;
import java.util.List;

/** Every rating of Homa, the latest first. {@code comment} is null when there is none. */
public record HomaRatingsResponse(List<Rating> ratings) {

    public record Rating(String reservationId, String party, int stars, String comment, Instant ratedAt) {}
}
