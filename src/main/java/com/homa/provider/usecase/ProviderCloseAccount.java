package com.homa.provider.usecase;

import com.homa.provider.domain.HelperStatus;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.CloseAccountRequest;
import com.homa.provider.usecase.port.in.ProviderCloser;
import com.homa.provider.usecase.port.out.OpenReservationRepository;
import com.homa.provider.usecase.port.out.PersonRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.time.Clock;

/**
 * The provider closes its account once it has no Requested or Reserved reservation left (SETUP-8). Customers can no
 * longer reserve it, so Reservation is told it cannot be reserved.
 */
public final class ProviderCloseAccount implements ProviderCloser {

    private final SignedInProviders signedIn;
    private final ProviderRepository providers;
    private final OpenReservationRepository openReservations;
    private final ProviderAnnouncer announcer;
    private final TeamDepartures departures;

    public ProviderCloseAccount(
            SignedInProviders signedIn,
            ProviderRepository providers,
            OpenReservationRepository openReservations,
            ProviderAnnouncer announcer,
            PersonRepository persons,
            Clock clock) {
        this.signedIn = signedIn;
        this.providers = providers;
        this.openReservations = openReservations;
        this.announcer = announcer;
        this.departures = new TeamDepartures(persons, providers, clock);
    }

    @Override
    public void close(CloseAccountRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        provider.close(openReservations.countFor(provider.id()));
        providers.save(provider);
        announcer.termsChanged(provider);
        departures.mayHaveLeft(provider.personId());
        provider.helpers().stream()
                .filter(helper -> helper.status() != HelperStatus.REMOVED)
                .forEach(helper -> departures.mayHaveLeft(helper.personId()));
    }
}
