package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ProviderTermsChangedIE;

/** Reservation's read model of the provider follows its terms; the holds already made are untouched (PRV-16). */
public interface ProviderTermsChangedIEHandler {

    void handle(ProviderTermsChangedIE event);
}
