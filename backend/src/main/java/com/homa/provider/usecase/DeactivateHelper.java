package com.homa.provider.usecase;

import com.homa.provider.domain.Team;
import com.homa.provider.usecase.dto.HelperDeactivationRequest;
import com.homa.provider.usecase.dto.HelperDeactivationResponse;
import com.homa.provider.usecase.port.in.HelperDeactivator;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;

public final class DeactivateHelper implements HelperDeactivator {

    private final ProviderRepository providers;
    private final TeamRepository teams;
    private final OfferingRepository offerings;
    private final ProviderTermsPublisher terms;

    public DeactivateHelper(ProviderRepository providers, TeamRepository teams, OfferingRepository offerings, ProviderTermsPublisher terms) {
        this.providers = providers;
        this.teams = teams;
        this.offerings = offerings;
        this.terms = terms;
    }

    @Override
    public HelperDeactivationResponse deactivate(HelperDeactivationRequest request) {
        Providers.load(providers, request.providerId());
        Team team = teams.of(request.providerId()).deactivate(request.helperId(), Providers.minimumHelpers(offerings, request.providerId()));
        teams.save(request.providerId(), team);
        terms.publish(request.providerId());
        return new HelperDeactivationResponse(team.activeHelpers());
    }
}
