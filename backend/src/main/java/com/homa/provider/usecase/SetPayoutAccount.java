package com.homa.provider.usecase;

import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.PayoutAccountRequest;
import com.homa.provider.usecase.dto.PayoutAccountResponse;
import com.homa.provider.usecase.port.in.PayoutAccountSetter;
import com.homa.provider.usecase.port.out.PayoutAccountVerifier;
import com.homa.provider.usecase.port.out.ProviderIEPublisher;
import com.homa.provider.usecase.port.out.ProviderNotifier;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.time.Clock;
import java.util.UUID;

public final class SetPayoutAccount implements PayoutAccountSetter {

    private final ProviderRepository providers;
    private final PayoutAccountVerifier verifier;
    private final ProviderNotifier notifier;
    private final ProviderIEPublisher publisher;
    private final ProviderTermsPublisher terms;
    private final Clock clock;

    public SetPayoutAccount(
            ProviderRepository providers,
            PayoutAccountVerifier verifier,
            ProviderNotifier notifier,
            ProviderIEPublisher publisher,
            ProviderTermsPublisher terms,
            Clock clock) {
        this.providers = providers;
        this.verifier = verifier;
        this.notifier = notifier;
        this.publisher = publisher;
        this.terms = terms;
        this.clock = clock;
    }

    @Override
    public PayoutAccountResponse set(PayoutAccountRequest request) {
        Provider provider = Providers.load(providers, request.providerId()).changePayoutAccount(request.accountReference());
        boolean holderMatches = verifier.holderMatchesIdentity(request.accountReference(), provider.owner().identityNumber());
        provider = provider.payoutAccountChecked(request.accountReference(), holderMatches);
        providers.save(provider);

        notifier.payoutAccountChanged(provider.id());
        publisher.publish(new PayoutAccountChangedIE(
                UUID.randomUUID(), clock.instant(), provider.id(), request.accountReference(), provider.hasVerifiedPayoutAccount()));
        terms.publish(provider.id());
        return new PayoutAccountResponse(provider.hasVerifiedPayoutAccount());
    }
}
