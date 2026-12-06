package com.homa.provider.usecase;

import com.homa.provider.domain.Provider;
import com.homa.provider.domain.Team;
import com.homa.provider.usecase.dto.OwnerAsHelperRequest;
import com.homa.provider.usecase.dto.OwnerAsHelperResponse;
import com.homa.provider.usecase.port.in.OwnerAsHelperAdder;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;

public final class AddOwnerAsHelper implements OwnerAsHelperAdder {

    private final ProviderRepository providers;
    private final TeamRepository teams;
    private final ProviderTermsPublisher terms;

    public AddOwnerAsHelper(ProviderRepository providers, TeamRepository teams, ProviderTermsPublisher terms) {
        this.providers = providers;
        this.teams = teams;
        this.terms = terms;
    }

    @Override
    public OwnerAsHelperResponse add(OwnerAsHelperRequest request) {
        Provider provider = Providers.load(providers, request.providerId());
        Team team = teams.of(provider.id()).addOwner(provider.owner());
        teams.save(provider.id(), team);
        terms.publish(provider.id());
        return new OwnerAsHelperResponse(team.activeHelpers());
    }
}
