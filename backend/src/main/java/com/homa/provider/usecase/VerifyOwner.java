package com.homa.provider.usecase;

import com.homa.kernel.MalaysiaTime;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.VerifiedIdentity;
import com.homa.provider.usecase.dto.OwnerVerificationRequest;
import com.homa.provider.usecase.dto.OwnerVerificationResponse;
import com.homa.provider.usecase.exception.IdentityCheckFailed;
import com.homa.provider.usecase.exception.ProviderAlreadyExists;
import com.homa.provider.usecase.port.in.OwnerVerifier;
import com.homa.provider.usecase.port.out.IdentityVerificationService;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.time.Clock;
import java.util.UUID;

public final class VerifyOwner implements OwnerVerifier {

    private final ProviderRepository providers;
    private final IdentityVerificationService identityService;
    private final Clock clock;

    public VerifyOwner(ProviderRepository providers, IdentityVerificationService identityService, Clock clock) {
        this.providers = providers;
        this.identityService = identityService;
        this.clock = clock;
    }

    @Override
    public OwnerVerificationResponse verify(OwnerVerificationRequest request) {
        if (providers.findBySubject(request.subject()).isPresent()) {
            throw new ProviderAlreadyExists("This sign-in already holds a provider");
        }
        VerifiedIdentity identity = identityService
                .passedCheck(request.checkReference())
                .orElseThrow(() -> new IdentityCheckFailed("The identity check did not pass"));
        Person owner = Person.owner(UUID.randomUUID().toString(), identity, MalaysiaTime.today(clock));
        Provider provider = Provider.open(UUID.randomUUID().toString(), request.subject(), owner);
        providers.save(provider);
        return new OwnerVerificationResponse(provider.id());
    }
}
