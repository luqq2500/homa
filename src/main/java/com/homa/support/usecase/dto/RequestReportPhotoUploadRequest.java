package com.homa.support.usecase.dto;

/** A signed-in customer or provider asks to upload one photo of this type and size for a report about a reservation. */
public record RequestReportPhotoUploadRequest(String account, String reservationId, String contentType, long sizeBytes) {}
