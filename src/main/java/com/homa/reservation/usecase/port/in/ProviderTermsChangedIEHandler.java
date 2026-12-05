package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ProviderTermsChangedIE;

/** Keeps what Reservation knows of a provider's terms and working hours. */
public interface ProviderTermsChangedIEHandler {

    void handle(ProviderTermsChangedIE event);
}
