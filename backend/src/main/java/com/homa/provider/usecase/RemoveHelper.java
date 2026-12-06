package com.homa.provider.usecase;

import com.homa.provider.domain.Team;
import com.homa.provider.usecase.dto.HelperRemovalRequest;
import com.homa.provider.usecase.dto.HelperRemovalResponse;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;

public final class RemoveHelper implements HelperRemover {

    private final ProviderRepository providers;
    private final TeamRepository teams;
    private final OfferingRepository offerings;
    private final ProviderTermsPublisher terms;

    public RemoveHelper(ProviderRepository providers, TeamRepository teams, OfferingRepository offerings, ProviderTermsPublisher terms) {
        this.providers = providers;
        this.teams = teams;
        this.offerings = offerings;
        this.terms = terms;
    }

    @Override
    public HelperRemovalResponse remove(HelperRemovalRequest request) {
        Providers.load(providers, request.providerId());
        Team team = teams.of(request.providerId()).remove(request.helperId(), Providers.minimumHelpers(offerings, request.providerId()));
        teams.save(request.providerId(), team);
        terms.publish(request.providerId());
        return new HelperRemovalResponse(team.activeHelpers());
    }
}
