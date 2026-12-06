package com.homa.provider.usecase.port.in;

import com.homa.ie.events.ProviderSuspensionLiftedIE;

/** Support lifted the suspension: the provider can be reserved again at once (RPT-12). */
public interface ProviderSuspensionLiftedIEHandler {

    void handle(ProviderSuspensionLiftedIE event);
}
