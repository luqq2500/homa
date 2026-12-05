package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.RemoveHelperRequest;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.out.PersonRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.time.Clock;

/** The provider removes a helper who no longer works for them (TEAM-4). */
public final class ProviderRemoveHelper implements HelperRemover {

    private final SignedInProviders signedIn;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;
    private final TeamDepartures departures;

    public ProviderRemoveHelper(
            SignedInProviders signedIn,
            ProviderRepository providers,
            ProviderAnnouncer announcer,
            PersonRepository persons,
            Clock clock) {
        this.signedIn = signedIn;
        this.providers = providers;
        this.announcer = announcer;
        this.departures = new TeamDepartures(persons, providers, clock);
    }

    @Override
    public void remove(RemoveHelperRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        PersonId helper = new PersonId(request.personId());
        provider.removeHelper(helper);
        providers.save(provider);
        announcer.termsChanged(provider);
        departures.mayHaveLeft(helper);
    }
}
