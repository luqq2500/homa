package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ReservationCompletionRequest;
import com.homa.reservation.usecase.dto.ReservationCompletionResponse;
import com.homa.reservation.usecase.exception.MediaNotLive;
import com.homa.reservation.usecase.port.in.ReservationCompleter;
import com.homa.reservation.usecase.port.out.LiveMediaStore;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

public final class CompleteReservation implements ReservationCompleter {

    private final ReservationRepository reservations;
    private final ReservationEnder ender;
    private final LiveMediaStore liveMedia;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public CompleteReservation(
            ReservationRepository reservations, ReservationEnder ender, LiveMediaStore liveMedia, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.ender = ender;
        this.liveMedia = liveMedia;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public ReservationCompletionResponse complete(ReservationCompletionRequest request) {
        Reservation reservation = Reservations.ofProvider(reservations, request.reservationId(), request.providerId());
        if (!liveMedia.areAllLive(request.mediaIds())) {
            throw new MediaNotLive("Completion media of reservation " + reservation.id() + " must be live media");
        }
        Reservation completed = reservation.complete(clock.instant(), request.mediaIds());
        ender.completed(completed);
        notifier.customerToldCompleted(completed);
        return new ReservationCompletionResponse(completed.status().name());
    }
}
