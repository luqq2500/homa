package com.homa.chat.usecase.ie;

import com.homa.chat.domain.ProviderId;
import com.homa.chat.usecase.port.in.ProviderTermsChangedIEHandler;
import com.homa.chat.usecase.port.out.ProviderDirectory;
import com.homa.ie.events.ProviderTermsChangedIE;

/**
 * A provider's terms changed: Chat keeps who it is, which account signs in for it and whether it can be reserved. An
 * announcement older than the one in use is ignored, so a late delivery cannot bring old news back.
 */
public final class HandleProviderTermsChangedIE implements ProviderTermsChangedIEHandler {

    private final ProviderDirectory providers;

    public HandleProviderTermsChangedIE(ProviderDirectory providers) {
        this.providers = providers;
    }

    @Override
    public void handle(ProviderTermsChangedIE event) {
        ProviderId id = new ProviderId(event.providerId());
        boolean newer = providers.find(id).map(known -> !known.asOf().isAfter(event.occurredAt())).orElse(true);
        if (newer) {
            providers.save(new ProviderDirectory.Entry(id, event.providerAccount(), event.reservable(), event.occurredAt()));
        }
    }
}
