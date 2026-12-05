package com.homa.provider.usecase.port.in;

/** Removes the identity data of the people who left every team twelve months ago. Runs on a schedule. */
public interface IdentityDataPurger {

    /** Returns how many people were purged. */
    int purge();
}
