package com.homa.provider.usecase;

import com.homa.provider.domain.AcceptancePolicy;
import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.Team;
import com.homa.provider.usecase.dto.OfferingsRequest;
import com.homa.provider.usecase.dto.OfferingsResponse;
import com.homa.provider.usecase.port.in.OfferingsSetter;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.PresetCatalogue;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;
import java.time.Duration;

public final class SetOfferings implements OfferingsSetter {

    private final ProviderRepository providers;
    private final TeamRepository teams;
    private final OfferingRepository offerings;
    private final PresetCatalogue presets;
    private final ProviderTermsPublisher terms;

    public SetOfferings(
            ProviderRepository providers, TeamRepository teams, OfferingRepository offerings, PresetCatalogue presets, ProviderTermsPublisher terms) {
        this.providers = providers;
        this.teams = teams;
        this.offerings = offerings;
        this.presets = presets;
        this.terms = terms;
    }

    @Override
    public OfferingsResponse set(OfferingsRequest request) {
        Provider provider = Providers.load(providers, request.providerId());
        Team team = teams.of(provider.id());
        Offering.Builder offering = Offering.choosing(presets.presets(), team.activeHelpers())
                .jobs(request.jobs())
                .tools(request.tools())
                .cities(request.cities())
                .hourlyRate(request.hourlyRate())
                .travelFee(request.travelFee())
                .policy(request.acceptancePolicy() == null ? null : AcceptancePolicy.valueOf(request.acceptancePolicy()));
        if (request.minimumNoticeMinutes() != null) {
            offering.minimumNotice(Duration.ofMinutes(request.minimumNoticeMinutes()));
        }
        if (request.minimumHelpers() != null) {
            offering.minimumHelpers(request.minimumHelpers());
        }
        if (request.minimumDurationMinutes() != null) {
            offering.minimumDuration(Duration.ofMinutes(request.minimumDurationMinutes()));
        }
        offerings.save(provider.id(), offering.build());
        terms.publish(provider.id());
        return new OfferingsResponse(provider.isReservable(team));
    }
}
