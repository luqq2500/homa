package com.homa.payment.usecase.port.out;

import com.homa.payment.domain.Payout;
import com.homa.payment.domain.ReservationId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PayoutRepository {

    Optional<Payout> find(ReservationId reservationId);

    /**
     * Stores a new payout, or a change to one that was loaded. Fails with a concurrent change when another change was
     * recorded since the payout was loaded, so a payout is sent once.
     */
    void save(Payout payout);

    /** The Waiting payouts whose Protection Window ended at or before {@code now} and that have no open report (PAID-2). */
    List<Payout> findWaitingToBeSent(Instant now);

    /** The payouts whose transfer failed once and are to be tried again (PAID-6). */
    List<Payout> findRetrying();
}
