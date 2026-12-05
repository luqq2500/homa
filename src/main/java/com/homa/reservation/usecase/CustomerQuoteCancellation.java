package com.homa.reservation.usecase;

import com.homa.reservation.domain.MoneyOutcome;
import com.homa.reservation.usecase.dto.QuoteCancellationRequest;
import com.homa.reservation.usecase.dto.QuoteCancellationResponse;
import com.homa.reservation.usecase.port.in.CancellationQuoter;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;

/** A customer sees what cancelling costs right now, before they decide to (CHANGE-4 to CHANGE-6). Nothing is cancelled. */
public final class CustomerQuoteCancellation implements CancellationQuoter {

    private final ReservationLookup lookup;
    private final Clock clock;

    public CustomerQuoteCancellation(
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            Clock clock) {
        this.lookup = new ReservationLookup(reservations, customers, providers);
        this.clock = clock;
    }

    @Override
    public QuoteCancellationResponse quote(QuoteCancellationRequest request) {
        MoneyOutcome outcome = lookup.ofCustomer(request.account(), request.reservationId())
                .quoteCancellation(clock.instant());
        return new QuoteCancellationResponse(outcome.providerEarning().sen(), outcome.customerRefund().sen());
    }
}
