package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ProviderCancellationRequest;
import com.homa.reservation.usecase.dto.ProviderCancellationResponse;
import com.homa.reservation.usecase.port.in.ProviderCanceller;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

public final class CancelReservationAsProvider implements ProviderCanceller {

    private final ReservationRepository reservations;
    private final ReservationEnder ender;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public CancelReservationAsProvider(ReservationRepository reservations, ReservationEnder ender, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.ender = ender;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public ProviderCancellationResponse cancel(ProviderCancellationRequest request) {
        Reservation cancelled = Reservations.ofProvider(reservations, request.reservationId(), request.providerId()).cancelByProvider(clock.instant());
        ender.ended(cancelled);
        notifier.customerToldProviderCancelled(cancelled);
        return new ProviderCancellationResponse(cancelled.outcome().refundToCustomer());
    }
}
