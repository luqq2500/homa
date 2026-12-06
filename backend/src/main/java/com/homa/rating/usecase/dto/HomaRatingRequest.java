package com.homa.rating.usecase.dto;

public record HomaRatingRequest(String reservationId, String ratedBy, String raterId, int stars, String comment) {}
