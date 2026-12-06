package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.dto.ReadCompletionPhotosRequest;
import com.homa.reservation.usecase.dto.ReadCompletionPhotosResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import com.homa.reservation.usecase.port.in.CompletionPhotoReader;
import com.homa.reservation.usecase.port.out.MediaStore;
import com.homa.reservation.usecase.port.out.ReservationRepository;

/**
 * Support reads the after-photos the provider gave when it marked the job Completed, as evidence for a report (HANDLE-5).
 * Who counts as Support is decided where the request enters.
 */
public final class SupportReadCompletionPhotos implements CompletionPhotoReader {

    private final ReservationRepository reservations;
    private final MediaStore media;

    public SupportReadCompletionPhotos(ReservationRepository reservations, MediaStore media) {
        this.reservations = reservations;
        this.media = media;
    }

    @Override
    public ReadCompletionPhotosResponse read(ReadCompletionPhotosRequest request) {
        Reservation reservation = reservations.find(new ReservationId(request.reservationId()))
                .orElseThrow(() -> new ReservationNotFound("There is no reservation " + request.reservationId()));
        return new ReadCompletionPhotosResponse(
                reservation.id().value(),
                reservation.status().label(),
                reservation.afterPhotos().stream().map(media::viewUrl).toList());
    }
}
