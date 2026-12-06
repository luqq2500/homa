package com.homa.reservation.usecase;

import com.homa.reservation.usecase.dto.RequestAfterPhotoUploadRequest;
import com.homa.reservation.usecase.dto.RequestAfterPhotoUploadResponse;
import com.homa.reservation.usecase.port.in.AfterPhotoUploader;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.MediaStore;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationRepository;

/**
 * The provider of a reservation is given a place to upload an after-photo, because a photo goes straight to storage and
 * never through the app. The key it gets back is the one to quote when marking the job Completed (HANDLE-3).
 */
public final class ProviderRequestAfterPhotoUpload implements AfterPhotoUploader {

    private final ReservationLookup lookup;
    private final MediaStore media;

    public ProviderRequestAfterPhotoUpload(
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            MediaStore media) {
        this.lookup = new ReservationLookup(reservations, customers, providers);
        this.media = media;
    }

    @Override
    public RequestAfterPhotoUploadResponse requestUpload(RequestAfterPhotoUploadRequest request) {
        String reservationId = lookup.ofProvider(request.account(), request.reservationId()).id().value();
        MediaStore.Slot slot = media.slot(reservationId, request.contentType(), request.sizeBytes());
        return new RequestAfterPhotoUploadResponse(slot.key(), slot.url(), slot.contentType(), slot.expiresAt());
    }
}
