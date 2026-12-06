package com.homa.provider.usecase.port.in;

import com.homa.ie.events.ProviderSuspendedIE;

/** Support suspended the provider: it can't be reserved (RPT-12). */
public interface ProviderSuspendedIEHandler {

    void handle(ProviderSuspendedIE event);
}
