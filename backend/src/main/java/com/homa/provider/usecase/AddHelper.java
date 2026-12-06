package com.homa.provider.usecase;

import com.homa.kernel.MalaysiaTime;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.VerifiedIdentity;
import com.homa.provider.usecase.dto.HelperAdditionRequest;
import com.homa.provider.usecase.dto.HelperAdditionResponse;
import com.homa.provider.usecase.exception.IdentityCheckFailed;
import com.homa.provider.usecase.port.in.HelperAdder;
import com.homa.provider.usecase.port.out.IdentityVerificationService;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;
import java.time.Clock;
import java.util.UUID;

public final class AddHelper implements HelperAdder {

    private final ProviderRepository providers;
    private final TeamRepository teams;
    private final IdentityVerificationService identityService;
    private final ProviderTermsPublisher terms;
    private final Clock clock;

    public AddHelper(
            ProviderRepository providers,
            TeamRepository teams,
            IdentityVerificationService identityService,
            ProviderTermsPublisher terms,
            Clock clock) {
        this.providers = providers;
        this.teams = teams;
        this.identityService = identityService;
        this.terms = terms;
        this.clock = clock;
    }

    @Override
    public HelperAdditionResponse add(HelperAdditionRequest request) {
        Providers.load(providers, request.providerId());
        VerifiedIdentity identity = identityService
                .passedCheck(request.checkReference())
                .orElseThrow(() -> new IdentityCheckFailed("The helper's identity check did not pass"));
        Person helper = Person.helper(UUID.randomUUID().toString(), identity, request.privacyConsent(), MalaysiaTime.today(clock));
        teams.save(request.providerId(), teams.of(request.providerId()).add(helper));
        terms.publish(request.providerId());
        return new HelperAdditionResponse(helper.id());
    }
}
