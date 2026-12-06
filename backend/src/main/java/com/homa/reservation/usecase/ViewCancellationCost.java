package com.homa.reservation.usecase;

import com.homa.reservation.domain.MoneyOutcome;
import com.homa.reservation.usecase.dto.CancellationCostRequest;
import com.homa.reservation.usecase.dto.CancellationCostResponse;
import com.homa.reservation.usecase.port.in.CancellationCostViewer;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

public final class ViewCancellationCost implements CancellationCostViewer {

    private final ReservationRepository reservations;
    private final Clock clock;

    public ViewCancellationCost(ReservationRepository reservations, Clock clock) {
        this.reservations = reservations;
        this.clock = clock;
    }

    @Override
    public CancellationCostResponse view(CancellationCostRequest request) {
        MoneyOutcome outcome = Reservations.ofCustomer(reservations, request.reservationId(), request.customerId()).cancellationOutcome(clock.instant());
        return new CancellationCostResponse(outcome.refundToCustomer(), outcome.earnedByProvider());
    }
}
