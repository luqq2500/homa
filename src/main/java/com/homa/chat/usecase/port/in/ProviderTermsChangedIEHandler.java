package com.homa.chat.usecase.port.in;

import com.homa.ie.events.ProviderTermsChangedIE;

/** Learns which account a provider signs in with and whether it can be reserved. */
public interface ProviderTermsChangedIEHandler {

    void handle(ProviderTermsChangedIE event);
}
