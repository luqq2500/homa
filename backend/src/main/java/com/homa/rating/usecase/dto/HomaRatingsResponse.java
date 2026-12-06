package com.homa.rating.usecase.dto;

public record HomaRatingsResponse(java.util.List<HomaRatingsResponse.Rating> ratings) {

    public record Rating(String reservationId, String ratedBy, int stars, String comment, java.time.Instant ratedAt) {}
}
