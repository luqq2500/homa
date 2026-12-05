package com.homa.reservation.usecase.port.in;

/** Expires the requests no provider answered by the deadline. Runs on a schedule. */
public interface RequestExpirer {

    /** Returns how many requests expired. */
    int expire();
}
