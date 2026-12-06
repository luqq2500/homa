package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ProviderSuspendedIE;

/** Every reservation of a suspended provider that hasn't ended is cancelled with a full refund (RPT-13). */
public interface ProviderSuspendedIEHandler {

    void handle(ProviderSuspendedIE event);
}
