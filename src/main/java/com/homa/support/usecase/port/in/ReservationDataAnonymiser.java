package com.homa.support.usecase.port.in;

/** Removes the words and photos of the resolved reports whose retention is over. Runs on a schedule. */
public interface ReservationDataAnonymiser {

    /** Returns how many reports were cleared. */
    int anonymise();
}
