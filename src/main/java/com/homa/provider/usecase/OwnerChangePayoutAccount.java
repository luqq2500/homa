package com.homa.provider.usecase;

import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ChangePayoutAccountRequest;
import com.homa.provider.usecase.dto.ChangePayoutAccountResponse;
import com.homa.provider.usecase.exception.PersonNotFound;
import com.homa.provider.usecase.port.in.PayoutAccountChanger;
import com.homa.provider.usecase.port.out.OwnerNotifier;
import com.homa.provider.usecase.port.out.PayoutAccountCheck;
import com.homa.provider.usecase.port.out.PayoutAccountVerifier;
import com.homa.provider.usecase.port.out.PersonRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;

/**
 * The owner changes the payout account. The payment provider checks that the owner holds it, using the owner's
 * name and number. An account in someone else's name is refused and nothing changes. The owner is told of every
 * change (SETUP-2, SETUP-6, SETUP-7).
 */
public final class OwnerChangePayoutAccount implements PayoutAccountChanger {

    private final SignedInOwners owners;
    private final PersonRepository persons;
    private final PayoutAccountVerifier verifier;
    private final ProviderRepository providers;
    private final OwnerNotifier notifier;
    private final ProviderAnnouncer announcer;

    public OwnerChangePayoutAccount(
            SignedInOwners owners,
            PersonRepository persons,
            PayoutAccountVerifier verifier,
            ProviderRepository providers,
            OwnerNotifier notifier,
            ProviderAnnouncer announcer) {
        this.owners = owners;
        this.persons = persons;
        this.verifier = verifier;
        this.providers = providers;
        this.notifier = notifier;
        this.announcer = announcer;
    }

    @Override
    public ChangePayoutAccountResponse change(ChangePayoutAccountRequest request) {
        Provider provider = owners.providerOf(request.signInProvider(), request.signInSubject());
        Person owner = persons.findById(provider.ownerId()).orElseThrow(() -> new PersonNotFound("The owner is not known"));
        PayoutAccountCheck check = verifier.check(request.accountToken(), owner.name(), owner.identityNumber());

        provider.changePayoutAccount(check.reference());
        provider.verifyPayoutAccount(check.reference(), check.heldInOwnersName());

        providers.save(provider);
        announcer.payoutAccountChanged(provider);
        announcer.termsChanged(provider);
        notifier.payoutAccountChanged(owner.id());
        return new ChangePayoutAccountResponse(check.reference().value(), provider.reservable());
    }
}
