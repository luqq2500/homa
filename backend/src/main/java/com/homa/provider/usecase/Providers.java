package com.homa.provider.usecase;

import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.exception.ProviderNotFound;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** What most use cases begin with: the provider they act on. */
final class Providers {

    private Providers() {}

    static Provider load(ProviderRepository providers, String providerId) {
        return providers.findById(providerId).orElseThrow(() -> new ProviderNotFound("There is no provider " + providerId));
    }

    /** The provider's minimum helpers (OFR-7): Homa's default until it sets an offering. */
    static int minimumHelpers(OfferingRepository offerings, String providerId) {
        return offerings.of(providerId).map(Offering::minimumHelpers).orElse(Offering.DEFAULT_MINIMUM_HELPERS);
    }
}
