package com.homa.provider.usecase.ie;

import com.homa.ie.events.ProviderSuspensionLiftedIE;
import com.homa.provider.usecase.ProviderTermsPublisher;
import com.homa.provider.usecase.port.in.ProviderSuspensionLiftedIEHandler;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** Clears the suspension and republishes the provider's terms, so search shows it again straight away (RPT-12). */
public final class HandleProviderSuspensionLiftedIE implements ProviderSuspensionLiftedIEHandler {

    private final ProviderRepository providers;
    private final ProviderTermsPublisher terms;

    public HandleProviderSuspensionLiftedIE(ProviderRepository providers, ProviderTermsPublisher terms) {
        this.providers = providers;
        this.terms = terms;
    }

    @Override
    public void handle(ProviderSuspensionLiftedIE event) {
        providers.findById(event.providerId()).ifPresent(provider -> {
            providers.save(provider.liftSuspension());
            terms.publish(provider.id());
        });
    }
}
