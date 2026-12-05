package com.homa.support.usecase;

import com.homa.support.domain.ProviderId;
import com.homa.support.usecase.dto.ReviewProviderRequest;
import com.homa.support.usecase.dto.ReviewProviderResponse;
import com.homa.support.usecase.exception.ProviderNotFound;
import com.homa.support.usecase.port.in.ProviderReviewer;
import com.homa.support.usecase.port.out.ProviderIncidents;
import com.homa.support.usecase.port.out.ProviderIncidents.Incident;
import com.homa.support.usecase.port.out.ProviderIncidents.Kind;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import com.homa.support.usecase.port.out.SuspensionRepository;
import java.util.List;

/**
 * Support sees a provider's cancellations and confirmed no-shows, and whether it is suspended, before it decides on a
 * suspension (REPORT-10, HANDLE-2). Who counts as Support is decided where the request enters.
 */
public final class SupportReviewProvider implements ProviderReviewer {

    private final ReservationFactsRepository facts;
    private final ProviderIncidents incidents;
    private final SuspensionRepository suspensions;

    public SupportReviewProvider(
            ReservationFactsRepository facts, ProviderIncidents incidents, SuspensionRepository suspensions) {
        this.facts = facts;
        this.incidents = incidents;
        this.suspensions = suspensions;
    }

    @Override
    public ReviewProviderResponse review(ReviewProviderRequest request) {
        ProviderId provider = new ProviderId(request.providerId());
        if (!facts.knowsProvider(provider)) {
            throw new ProviderNotFound("Support knows no reservation of provider " + request.providerId());
        }
        List<Incident> all = incidents.of(provider);
        return new ReviewProviderResponse(
                provider.value(),
                suspensions.findActive(provider).isPresent(),
                count(all, Kind.CANCELLATION),
                count(all, Kind.NO_SHOW),
                all.stream()
                        .map(incident -> new ReviewProviderResponse.Incident(
                                incident.kind().name(), incident.reservationId(), incident.at()))
                        .toList());
    }

    private static int count(List<Incident> all, Kind kind) {
        return (int) all.stream().filter(incident -> incident.kind() == kind).count();
    }
}
