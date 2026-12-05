package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.PersonId;

/** Tells an owner something in the provider app. */
public interface OwnerNotifier {

    /** An external calendar could not be read, so Homa keeps using the last one it read (OFFER-5). */
    void calendarSyncFailed(PersonId owner);

    /** The payout account changed (SETUP-7). */
    void payoutAccountChanged(PersonId owner);
}
