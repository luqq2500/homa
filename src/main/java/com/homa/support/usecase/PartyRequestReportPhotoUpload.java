package com.homa.support.usecase;

import com.homa.support.domain.ReservationId;
import com.homa.support.usecase.dto.RequestReportPhotoUploadRequest;
import com.homa.support.usecase.dto.RequestReportPhotoUploadResponse;
import com.homa.support.usecase.exception.ReservationNotFound;
import com.homa.support.usecase.port.in.ReportPhotoUploader;
import com.homa.support.usecase.port.out.MediaStore;
import com.homa.support.usecase.port.out.ReservationFactsRepository;

/**
 * The customer or the provider of a reservation is given a place to upload the photo of a report or an answer, because
 * a photo goes straight to storage and never through the app (REPORT-3, REPORT-5). For anyone else the reservation does
 * not exist.
 */
public final class PartyRequestReportPhotoUpload implements ReportPhotoUploader {

    private final ReservationFactsRepository facts;
    private final MediaStore media;

    public PartyRequestReportPhotoUpload(ReservationFactsRepository facts, MediaStore media) {
        this.facts = facts;
        this.media = media;
    }

    @Override
    public RequestReportPhotoUploadResponse requestUpload(RequestReportPhotoUploadRequest request) {
        String reservationId = facts.find(new ReservationId(request.reservationId()))
                .filter(known -> known.partyOf(request.account()).isPresent())
                .orElseThrow(() ->
                        new ReservationNotFound("There is no reservation " + request.reservationId() + " for you"))
                .reservationId()
                .value();
        MediaStore.Slot slot = media.slot(reservationId, request.contentType(), request.sizeBytes());
        return new RequestReportPhotoUploadResponse(slot.key(), slot.url(), slot.contentType(), slot.expiresAt());
    }
}
