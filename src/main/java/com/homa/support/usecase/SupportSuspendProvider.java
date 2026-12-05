package com.homa.support.usecase;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.support.domain.ProviderId;
import com.homa.support.domain.Suspension;
import com.homa.support.usecase.dto.SuspendProviderRequest;
import com.homa.support.usecase.dto.SuspendProviderResponse;
import com.homa.support.usecase.exception.ProviderAlreadySuspended;
import com.homa.support.usecase.exception.ProviderNotFound;
import com.homa.support.usecase.port.in.ProviderSuspender;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import com.homa.support.usecase.port.out.SuspensionRepository;
import java.time.Clock;
import java.util.UUID;

/**
 * Support suspends a provider, and it lasts until Support lifts it. Provider stops being reservable and Reservation ends
 * the provider's unfinished reservations with full refunds (REPORT-10, REPORT-11). Who counts as Support is decided where
 * the request enters.
 */
public final class SupportSuspendProvider implements ProviderSuspender {

    private final ReservationFactsRepository facts;
    private final SuspensionRepository suspensions;
    private final SupportIEPublisher publisher;
    private final Clock clock;

    public SupportSuspendProvider(
            ReservationFactsRepository facts,
            SuspensionRepository suspensions,
            SupportIEPublisher publisher,
            Clock clock) {
        this.facts = facts;
        this.suspensions = suspensions;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public SuspendProviderResponse suspend(SuspendProviderRequest request) {
        ProviderId provider = new ProviderId(request.providerId());
        if (!facts.knowsProvider(provider)) {
            throw new ProviderNotFound("Support knows no reservation of provider " + request.providerId());
        }
        if (suspensions.findActive(provider).isPresent()) {
            throw new ProviderAlreadySuspended("Provider " + request.providerId() + " is suspended already");
        }
        Suspension suspension = Suspension.of(provider, request.reason(), clock.instant());
        suspensions.save(suspension);
        publisher.publish(new ProviderSuspendedIE(
                UUID.randomUUID().toString(), clock.instant(), provider.value(), suspension.reason()));
        return new SuspendProviderResponse(provider.value(), suspension.suspendedAt());
    }
}
