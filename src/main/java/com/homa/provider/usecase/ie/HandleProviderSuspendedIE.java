package com.homa.provider.usecase.ie;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.ProviderAnnouncer;
import com.homa.provider.usecase.exception.ProviderNotFound;
import com.homa.provider.usecase.port.in.ProviderSuspendedIEHandler;
import com.homa.provider.usecase.port.out.ProviderRepository;

/**
 * Support suspended the provider: it stops being reservable until the suspension is lifted, and Reservation is told
 * (REPORT-10, SETUP-2). A provider that is suspended already is left as it is.
 */
public final class HandleProviderSuspendedIE implements ProviderSuspendedIEHandler {

    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public HandleProviderSuspendedIE(ProviderRepository providers, ProviderAnnouncer announcer) {
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void handle(ProviderSuspendedIE event) {
        Provider provider = providers.findById(new ProviderId(event.providerId()))
                .orElseThrow(() -> new ProviderNotFound("There is no provider " + event.providerId()));
        if (provider.suspended()) {
            return;
        }
        provider.suspend();
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
