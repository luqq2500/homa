package com.homa.reservation.usecase.dto;

/** The provider's signed-in account asks to upload one after-photo of this type and size for a reservation (HANDLE-3). */
public record RequestAfterPhotoUploadRequest(String account, String reservationId, String contentType, long sizeBytes) {}
