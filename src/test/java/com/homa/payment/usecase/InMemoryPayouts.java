package com.homa.payment.usecase;

import com.homa.payment.domain.Payout;
import com.homa.payment.domain.PayoutStatus;
import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.port.out.PayoutRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Payouts kept in memory. What is stored and what is loaded are copies, as with a database, so only a save keeps a change. */
final class InMemoryPayouts implements PayoutRepository {

    private final Map<ReservationId, Payout> stored = new HashMap<>();

    @Override
    public Optional<Payout> find(ReservationId reservationId) {
        return Optional.ofNullable(stored.get(reservationId)).map(InMemoryPayouts::copy);
    }

    @Override
    public void save(Payout payout) {
        stored.put(payout.reservationId(), copy(payout));
    }

    @Override
    public List<Payout> findWaitingToBeSent(Instant now) {
        return stored.values().stream()
                .filter(payout -> payout.status() == PayoutStatus.WAITING)
                .filter(payout -> !payout.protectionWindowEnd().isAfter(now))
                .filter(payout -> payout.openReports() == 0)
                .map(InMemoryPayouts::copy)
                .toList();
    }

    @Override
    public List<Payout> findRetrying() {
        return stored.values().stream()
                .filter(payout -> payout.status() == PayoutStatus.RETRYING)
                .map(InMemoryPayouts::copy)
                .toList();
    }

    int count() {
        return stored.size();
    }

    private static Payout copy(Payout payout) {
        return Payout.restore(
                payout.reservationId(),
                payout.providerId(),
                payout.earning(),
                payout.platformFee(),
                payout.protectionWindowEnd(),
                payout.openReports(),
                payout.status(),
                payout.version());
    }
}
