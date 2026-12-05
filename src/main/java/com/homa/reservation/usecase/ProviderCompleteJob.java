package com.homa.reservation.usecase;

import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.MoneyOutcome;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.CompleteJobRequest;
import com.homa.reservation.usecase.dto.CompleteJobResponse;
import com.homa.reservation.usecase.port.in.JobCompleter;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.util.Optional;

/**
 * A provider marks a job Completed with an after-photo, and the customer is told with the photo. No customer
 * confirmation is needed (HANDLE-3, JOB-3). Payment pays the provider for the hours booked, once the Protection Window
 * has ended with no open report (JOB-2, PAID-2).
 */
public final class ProviderCompleteJob implements JobCompleter {

    private final ReservationLookup lookup;
    private final CustomerProfileRepository customers;
    private final ReservationEnding ending;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public ProviderCompleteJob(
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            ReservationNotifier notifier,
            Clock clock) {
        this.lookup = new ReservationLookup(reservations, customers, providers);
        this.customers = customers;
        this.ending = new ReservationEnding(reservations, providerSchedules, customerSchedules, publisher, clock);
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public CompleteJobResponse complete(CompleteJobRequest request) {
        Reservation reservation = lookup.ofProvider(request.account(), request.reservationId());
        MoneyOutcome outcome = reservation.complete(clock.instant(), request.afterPhotos());
        Optional<String> customerAccount =
                customers.find(reservation.checkout().customerId()).map(CustomerProfile::account);
        ending.settleCompleted(reservation, outcome, customerAccount.orElse(null), request.account());
        customerAccount.ifPresent(account -> notifier.jobCompleted(
                account, reservation.id().value(), reservation.afterPhotos().get(0)));
        return new CompleteJobResponse(
                reservation.status().label(), reservation.protectionWindow().end());
    }
}
