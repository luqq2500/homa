package com.homa.provider.usecase.ie;

import com.homa.ie.events.ProviderSuspensionLiftedIE;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.ProviderAnnouncer;
import com.homa.provider.usecase.exception.ProviderNotFound;
import com.homa.provider.usecase.port.in.ProviderSuspensionLiftedIEHandler;
import com.homa.provider.usecase.port.out.ProviderRepository;

/**
 * Support lifted the provider's suspension: it is reservable again if nothing else stops it, and Reservation is told
 * (REPORT-10, SETUP-2). A provider that is not suspended is left as it is.
 */
public final class HandleProviderSuspensionLiftedIE implements ProviderSuspensionLiftedIEHandler {

    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public HandleProviderSuspensionLiftedIE(ProviderRepository providers, ProviderAnnouncer announcer) {
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void handle(ProviderSuspensionLiftedIE event) {
        Provider provider = providers.findById(new ProviderId(event.providerId()))
                .orElseThrow(() -> new ProviderNotFound("There is no provider " + event.providerId()));
        if (!provider.suspended()) {
            return;
        }
        provider.liftSuspension();
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
