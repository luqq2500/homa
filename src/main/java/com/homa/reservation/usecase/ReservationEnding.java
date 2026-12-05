package com.homa.reservation.usecase;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerSchedule;
import com.homa.reservation.domain.MoneyOutcome;
import com.homa.reservation.domain.ProviderSchedule;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.util.UUID;

/**
 * What follows a reservation that has just ended or been completed: both schedules are free again (RES-10, RES-11), the
 * reservation is stored as it ended, and Payment and the others are told what each side gets (CHANGE-7, HANDLE-1,
 * RES-17, HANDLE-3).
 */
public final class ReservationEnding {

    private final ReservationRepository reservations;
    private final ProviderScheduleRepository providerSchedules;
    private final CustomerScheduleRepository customerSchedules;
    private final ReservationIEPublisher publisher;
    private final Clock clock;

    public ReservationEnding(
            ReservationRepository reservations,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        this.reservations = reservations;
        this.providerSchedules = providerSchedules;
        this.customerSchedules = customerSchedules;
        this.publisher = publisher;
        this.clock = clock;
    }

    public void settle(Reservation reservation, MoneyOutcome outcome) {
        Checkout checkout = reservation.checkout();
        freeTheTimeAndStore(reservation);
        publisher.publish(new ReservationEndedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                reservation.id().value(),
                checkout.customerId().value(),
                checkout.providerId().value(),
                reservation.status().name(),
                reservation.endCause().map(Enum::name).orElse(null),
                outcome.customerRefund(),
                outcome.providerEarning(),
                reservation.protectionWindow().end(),
                reservation.endedBeforeStart()));
    }

    /** The job was marked Completed: the time is free, and Payment is told what the provider earns (HANDLE-3, PAID-2). */
    void settleCompleted(
            Reservation reservation, MoneyOutcome outcome, String customerAccount, String providerAccount) {
        Checkout checkout = reservation.checkout();
        freeTheTimeAndStore(reservation);
        publisher.publish(new ReservationCompletedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                reservation.id().value(),
                checkout.customerId().value(),
                customerAccount,
                checkout.providerId().value(),
                providerAccount,
                outcome.providerEarning(),
                reservation.protectionWindow().end()));
    }

    private void freeTheTimeAndStore(Reservation reservation) {
        Checkout checkout = reservation.checkout();
        ProviderSchedule providerSchedule = providerSchedules.load(checkout.providerId());
        providerSchedule.release(reservation.id());
        providerSchedules.save(providerSchedule);
        CustomerSchedule customerSchedule = customerSchedules.load(checkout.customerId());
        customerSchedule.release(reservation.id());
        customerSchedules.save(customerSchedule);
        reservations.save(reservation);
    }
}
