package com.homa.provider.usecase;

import com.homa.provider.domain.Team;
import com.homa.provider.usecase.dto.HelperReactivationRequest;
import com.homa.provider.usecase.dto.HelperReactivationResponse;
import com.homa.provider.usecase.port.in.HelperReactivator;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;

public final class ReactivateHelper implements HelperReactivator {

    private final ProviderRepository providers;
    private final TeamRepository teams;
    private final ProviderTermsPublisher terms;

    public ReactivateHelper(ProviderRepository providers, TeamRepository teams, ProviderTermsPublisher terms) {
        this.providers = providers;
        this.teams = teams;
        this.terms = terms;
    }

    @Override
    public HelperReactivationResponse reactivate(HelperReactivationRequest request) {
        Providers.load(providers, request.providerId());
        Team team = teams.of(request.providerId()).reactivate(request.helperId());
        teams.save(request.providerId(), team);
        terms.publish(request.providerId());
        return new HelperReactivationResponse(team.activeHelpers());
    }
}
