package com.homa.provider.usecase.port.in;

import com.homa.ie.events.ProviderSuspensionLiftedIE;

/** Support lifted the provider's suspension: it can be reserved again. */
public interface ProviderSuspensionLiftedIEHandler {

    void handle(ProviderSuspensionLiftedIE event);
}
