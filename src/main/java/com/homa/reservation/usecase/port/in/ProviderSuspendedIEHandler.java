package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ProviderSuspendedIE;

/** Support suspended a provider: its Requested and Reserved reservations end with full refunds (REPORT-11). */
public interface ProviderSuspendedIEHandler {

    void handle(ProviderSuspendedIE event);
}
