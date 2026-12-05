package com.homa.reservation.usecase.port.in;

/** Clears the personal data of the reservations whose retention is over. Runs on a schedule. */
public interface ReservationDataAnonymiser {

    /** Returns how many reservations were cleared. */
    int anonymise();
}
