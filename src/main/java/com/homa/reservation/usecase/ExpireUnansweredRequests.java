package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.port.in.RequestExpirer;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** A request no provider answered by its deadline expires, and the customer is refunded in full (RES-17). */
public final class ExpireUnansweredRequests implements RequestExpirer {

    private final ReservationRepository reservations;
    private final ReservationEnding ending;
    private final ReservationNotices notices;
    private final Clock clock;

    public ExpireUnansweredRequests(
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            ReservationNotifier notifier,
            Clock clock) {
        this.reservations = reservations;
        this.ending = new ReservationEnding(reservations, providerSchedules, customerSchedules, publisher, clock);
        this.notices = new ReservationNotices(customers, providers, notifier);
        this.clock = clock;
    }

    @Override
    public int expire() {
        Instant now = clock.instant();
        List<Reservation> unanswered = reservations.findRequestedWithDeadlineReachedBy(now);
        for (Reservation reservation : unanswered) {
            ending.settle(reservation, reservation.expire(now));
            notices.expired(reservation);
        }
        return unanswered.size();
    }
}
