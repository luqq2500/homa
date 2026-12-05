package com.homa.reservation.usecase.ie;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.CustomerSchedule;
import com.homa.reservation.domain.ProviderSchedule;
import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.domain.RejectionReason;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.exception.CannotReserve;
import com.homa.reservation.usecase.ReservationNotices;
import com.homa.reservation.usecase.exception.CheckoutNotFound;
import com.homa.reservation.usecase.exception.CustomerNotRegistered;
import com.homa.reservation.usecase.port.in.PaymentConfirmedIEHandler;
import com.homa.reservation.usecase.port.out.CheckoutRepository;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * The payment of a checkout was confirmed. The provider's time and the customer's time are claimed in the order the
 * payments are recorded, so the first confirmed payment wins (RES-12). The checkout then becomes a Requested
 * reservation, or a Reserved one when the provider takes reservations Instant (RES-8, RES-14). When the time cannot be
 * had, nothing is kept, and Payment is told to refund the customer in full (RES-12).
 */
public final class HandlePaymentConfirmedIE implements PaymentConfirmedIEHandler {

    private final CheckoutRepository checkouts;
    private final ReservationRepository reservations;
    private final CustomerProfileRepository customers;
    private final ProviderTermsRepository providers;
    private final ProviderScheduleRepository providerSchedules;
    private final CustomerScheduleRepository customerSchedules;
    private final ReservationIEPublisher publisher;
    private final ReservationNotices notices;
    private final Clock clock;

    public HandlePaymentConfirmedIE(
            CheckoutRepository checkouts,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            ReservationNotifier notifier,
            Clock clock) {
        this.checkouts = checkouts;
        this.reservations = reservations;
        this.customers = customers;
        this.providers = providers;
        this.providerSchedules = providerSchedules;
        this.customerSchedules = customerSchedules;
        this.publisher = publisher;
        this.notices = new ReservationNotices(customers, providers, notifier);
        this.clock = clock;
    }

    @Override
    public void handle(PaymentConfirmedIE event) {
        ReservationId id = new ReservationId(event.checkoutId());
        if (reservations.find(id).isPresent()) {
            return;
        }
        Checkout checkout = checkouts.find(id)
                .orElseThrow(() -> new CheckoutNotFound("There is no checkout " + event.checkoutId()));
        try {
            reserve(checkout, event);
        } catch (CannotReserve rejected) {
            publisher.publish(new CheckoutRejectedIE(
                    UUID.randomUUID().toString(), clock.instant(), id.value(), rejected.reason().name()));
        }
    }

    private void reserve(Checkout checkout, PaymentConfirmedIE event) {
        ProviderTerms provider = providers.find(checkout.providerId())
                .orElseThrow(() -> new CannotReserve(RejectionReason.NOT_RESERVABLE, "Homa no longer knows this provider"));
        CustomerProfile customer = customers.find(checkout.customerId())
                .orElseThrow(() -> new CustomerNotRegistered("There is no customer " + checkout.customerId().value()));
        Reservation reservation = Reservation.request(checkout, provider, event.confirmedAt());
        ProviderSchedule providerSchedule = providerSchedules.load(checkout.providerId());
        providerSchedule.claim(checkout.id(), checkout.job(), checkout.terms().buffer());
        CustomerSchedule customerSchedule = customerSchedules.load(checkout.customerId());
        customerSchedule.claim(checkout.id(), checkout.job());
        providerSchedules.save(providerSchedule);
        customerSchedules.save(customerSchedule);
        reservations.save(reservation);
        publisher.publish(new ReservationRequestedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                checkout.id().value(),
                checkout.customerId().value(),
                customer.account(),
                checkout.providerId().value(),
                provider.providerAccount(),
                checkout.job().start(),
                checkout.job().end(),
                reservation.protectionWindow().end()));
        tellTheParties(reservation);
    }

    private void tellTheParties(Reservation reservation) {
        if (reservation.status() == ReservationStatus.REQUESTED) {
            notices.aNewRequest(reservation);
        } else {
            notices.reserved(reservation);
        }
    }
}
