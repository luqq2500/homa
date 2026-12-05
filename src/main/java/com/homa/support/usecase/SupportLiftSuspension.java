package com.homa.support.usecase;

import com.homa.ie.events.ProviderSuspensionLiftedIE;
import com.homa.support.domain.ProviderId;
import com.homa.support.domain.Suspension;
import com.homa.support.usecase.dto.LiftSuspensionRequest;
import com.homa.support.usecase.dto.LiftSuspensionResponse;
import com.homa.support.usecase.exception.SuspensionNotFound;
import com.homa.support.usecase.port.in.SuspensionLifter;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import com.homa.support.usecase.port.out.SuspensionRepository;
import java.time.Clock;
import java.util.UUID;

/** Support lifts a provider's suspension, and Provider is reservable again (REPORT-10). Who counts as Support is decided where the request enters. */
public final class SupportLiftSuspension implements SuspensionLifter {

    private final SuspensionRepository suspensions;
    private final SupportIEPublisher publisher;
    private final Clock clock;

    public SupportLiftSuspension(SuspensionRepository suspensions, SupportIEPublisher publisher, Clock clock) {
        this.suspensions = suspensions;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public LiftSuspensionResponse lift(LiftSuspensionRequest request) {
        ProviderId provider = new ProviderId(request.providerId());
        Suspension suspension = suspensions.findActive(provider)
                .orElseThrow(() -> new SuspensionNotFound("Provider " + request.providerId() + " is not suspended"));
        suspension.lift(clock.instant());
        suspensions.save(suspension);
        publisher.publish(new ProviderSuspensionLiftedIE(UUID.randomUUID().toString(), clock.instant(), provider.value()));
        return new LiftSuspensionResponse(provider.value(), clock.instant());
    }
}
