package com.homa.provider.usecase;

import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.SignInSubject;
import com.homa.provider.usecase.dto.OnboardProviderRequest;
import com.homa.provider.usecase.dto.OnboardProviderResponse;
import com.homa.provider.usecase.exception.ProviderAlreadyOpened;
import com.homa.provider.usecase.port.in.ProviderOnboarder;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** An owner signs in, verifies themselves with their MyKad or MyPR, and opens a provider (SETUP-1, SETUP-9). */
public final class OwnerOnboardProvider implements ProviderOnboarder {

    private final ProviderRepository providers;
    private final PersonVerifier personVerifier;

    public OwnerOnboardProvider(ProviderRepository providers, PersonVerifier personVerifier) {
        this.providers = providers;
        this.personVerifier = personVerifier;
    }

    @Override
    public OnboardProviderResponse onboard(OnboardProviderRequest request) {
        SignInSubject subject = SignedInOwners.subjectOf(request.signInProvider(), request.signInSubject());
        if (providers.findBySignInSubject(subject).isPresent()) {
            throw new ProviderAlreadyOpened("This Google or Apple account already has a provider account");
        }
        Person owner = personVerifier.verify(request.verificationId());
        Provider provider = Provider.open(ProviderId.generate(), request.providerName(), owner, subject);
        providers.save(provider);
        return new OnboardProviderResponse(provider.id().value(), owner.id().value());
    }
}
