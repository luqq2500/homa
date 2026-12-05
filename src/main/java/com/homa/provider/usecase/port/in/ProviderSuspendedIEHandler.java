package com.homa.provider.usecase.port.in;

import com.homa.ie.events.ProviderSuspendedIE;

/** Support suspended the provider: it can no longer be reserved. */
public interface ProviderSuspendedIEHandler {

    void handle(ProviderSuspendedIE event);
}
