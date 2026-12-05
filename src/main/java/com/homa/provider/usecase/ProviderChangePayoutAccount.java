package com.homa.provider.usecase;

import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ChangePayoutAccountRequest;
import com.homa.provider.usecase.dto.ChangePayoutAccountResponse;
import com.homa.provider.usecase.exception.PersonNotFound;
import com.homa.provider.usecase.port.in.PayoutAccountChanger;
import com.homa.provider.usecase.port.out.ProviderNotifier;
import com.homa.provider.usecase.port.out.PayoutAccountCheck;
import com.homa.provider.usecase.port.out.PayoutAccountVerifier;
import com.homa.provider.usecase.port.out.PersonRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;

/**
 * The provider changes the payout account. The payment provider checks that the provider holds it, using their name
 * and number. An account in someone else's name is refused and nothing changes. The provider is told of every change
 * (SETUP-2, SETUP-6, SETUP-7).
 */
public final class ProviderChangePayoutAccount implements PayoutAccountChanger {

    private final SignedInProviders signedIn;
    private final PersonRepository persons;
    private final PayoutAccountVerifier verifier;
    private final ProviderRepository providers;
    private final ProviderNotifier notifier;
    private final ProviderAnnouncer announcer;

    public ProviderChangePayoutAccount(
            SignedInProviders signedIn,
            PersonRepository persons,
            PayoutAccountVerifier verifier,
            ProviderRepository providers,
            ProviderNotifier notifier,
            ProviderAnnouncer announcer) {
        this.signedIn = signedIn;
        this.persons = persons;
        this.verifier = verifier;
        this.providers = providers;
        this.notifier = notifier;
        this.announcer = announcer;
    }

    @Override
    public ChangePayoutAccountResponse change(ChangePayoutAccountRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        Person person = persons.findById(provider.personId()).orElseThrow(() -> new PersonNotFound("The provider is not known"));
        PayoutAccountCheck check = verifier.check(request.accountToken(), person.name(), person.identityNumber());

        provider.changePayoutAccount(check.reference());
        provider.verifyPayoutAccount(check.reference(), check.heldByProvider());

        providers.save(provider);
        announcer.payoutAccountChanged(provider);
        announcer.termsChanged(provider);
        notifier.payoutAccountChanged(person.id());
        return new ChangePayoutAccountResponse(check.reference().value(), provider.reservable());
    }
}
