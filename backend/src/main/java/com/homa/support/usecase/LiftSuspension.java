package com.homa.support.usecase;

import com.homa.ie.events.ProviderSuspensionLiftedIE;
import com.homa.support.domain.Suspension;
import com.homa.support.usecase.dto.SuspensionLiftRequest;
import com.homa.support.usecase.dto.SuspensionLiftResponse;
import com.homa.support.usecase.exception.SuspensionNotFound;
import com.homa.support.usecase.port.in.SuspensionLifter;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import com.homa.support.usecase.port.out.SuspensionRepository;
import java.time.Clock;
import java.util.UUID;

public final class LiftSuspension implements SuspensionLifter {

    private final SuspensionRepository suspensions;
    private final SupportIEPublisher publisher;
    private final Clock clock;

    public LiftSuspension(SuspensionRepository suspensions, SupportIEPublisher publisher, Clock clock) {
        this.suspensions = suspensions;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public SuspensionLiftResponse lift(SuspensionLiftRequest request) {
        Suspension suspension = suspensions.find(request.suspensionId()).orElseThrow(() -> new SuspensionNotFound("No suspension " + request.suspensionId()));
        Suspension lifted = suspension.lift(clock.instant());
        suspensions.save(lifted);
        publisher.publish(new ProviderSuspensionLiftedIE(UUID.randomUUID(), clock.instant(), lifted.providerId()));
        return new SuspensionLiftResponse(lifted.providerId());
    }
}
