package com.homa.reservation.usecase.dto;

import java.util.List;

/** The after-photos of a reservation, empty until the provider marks the job Completed. */
public record ReadCompletionPhotosResponse(String reservationId, String status, List<String> afterPhotos) {}
