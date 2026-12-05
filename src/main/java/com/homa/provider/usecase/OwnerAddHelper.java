package com.homa.provider.usecase;

import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.AddHelperRequest;
import com.homa.provider.usecase.dto.AddHelperResponse;
import com.homa.provider.usecase.port.in.HelperAdder;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The owner adds a helper, who is verified on the owner's phone and agrees to the privacy notice there (TEAM-1). */
public final class OwnerAddHelper implements HelperAdder {

    private final SignedInOwners owners;
    private final PersonVerifier personVerifier;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public OwnerAddHelper(
            SignedInOwners owners,
            PersonVerifier personVerifier,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        this.owners = owners;
        this.personVerifier = personVerifier;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public AddHelperResponse add(AddHelperRequest request) {
        Provider provider = owners.providerOf(request.signInProvider(), request.signInSubject());
        Person helper = personVerifier.verify(request.verificationId());
        provider.addHelper(helper.id());
        providers.save(provider);
        announcer.termsChanged(provider);
        return new AddHelperResponse(helper.id().value(), helper.name());
    }
}
