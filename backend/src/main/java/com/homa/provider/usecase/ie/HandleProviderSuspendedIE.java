package com.homa.provider.usecase.ie;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.provider.usecase.ProviderTermsPublisher;
import com.homa.provider.usecase.port.in.ProviderSuspendedIEHandler;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** Marks the provider suspended and tells Reservation it can't be reserved (RPT-12). */
public final class HandleProviderSuspendedIE implements ProviderSuspendedIEHandler {

    private final ProviderRepository providers;
    private final ProviderTermsPublisher terms;

    public HandleProviderSuspendedIE(ProviderRepository providers, ProviderTermsPublisher terms) {
        this.providers = providers;
        this.terms = terms;
    }

    @Override
    public void handle(ProviderSuspendedIE event) {
        providers.findById(event.providerId()).ifPresent(provider -> {
            providers.save(provider.suspend());
            terms.publish(provider.id());
        });
    }
}
