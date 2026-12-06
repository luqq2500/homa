package com.homa.reservation.usecase;

import static com.homa.reservation.domain.ReservationFixtures.SATURDAY_10_TO_14;
import static com.homa.reservation.domain.ReservationFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.CheckoutStartedIE;
import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.AcceptancePolicy;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.CustomerSchedule;
import com.homa.reservation.domain.ProviderCapacity;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationFixtures;
import com.homa.reservation.domain.exception.RuleViolation;
import com.homa.reservation.usecase.dto.AvailabilityRequest;
import com.homa.reservation.usecase.dto.CheckoutStartRequest;
import com.homa.reservation.usecase.dto.ProviderSearchRequest;
import com.homa.reservation.usecase.exception.CustomerNotReady;
import com.homa.reservation.usecase.exception.ProviderNotFound;
import com.homa.reservation.usecase.ie.HandlePaymentConfirmedIE;
import java.time.LocalDate;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CheckoutUseCasesTest {

    private final ReservationWorld world = new ReservationWorld();

    private StartCheckout checkoutStarter() {
        return new StartCheckout(world.checkoutRepository, world.profileRepository, world.capacityRepository, world.scheduleRepository, world.publisher, world.clock);
    }

    private CheckoutStartRequest standardRequest() {
        return new CheckoutStartRequest("aisyah", "kemas-home", Set.of("kitchen cleaning", "laundry folding"), at(12, 10, 0), 240, 2);
    }

    private HandlePaymentConfirmedIE paymentHandler() {
        return new HandlePaymentConfirmedIE(
                world.checkoutRepository, world.reservationRepository, world.capacityRepository, world.scheduleRepository, world.publisher, world.notifier, world.clock);
    }

    private PaymentConfirmedIE confirmed(String checkoutId) {
        return new PaymentConfirmedIE(UUID.randomUUID(), at(7, 20, 0), checkoutId, Money.ofSen(22000));
    }

    private Checkout seedCheckout(String id, String customerId, ProviderCapacity capacity) {
        world.capacities.put(capacity.terms().providerId(), capacity);
        Checkout checkout = Checkout.start(id, new com.homa.reservation.domain.CustomerDetails(customerId, customerId, "address", "Salak Tinggi", "note"),
                capacity.terms(), Set.of("kitchen cleaning"), SATURDAY_10_TO_14, 2, capacity, at(7, 19, 58), ReservationFixtures.VALUES);
        world.checkouts.put(id, checkout);
        return checkout;
    }

    // ---- search (SRCH-1 to SRCH-4) ----------------------------------------------------------------------------

    @Test
    @Tag("SRCH-1")
    @Tag("SRCH-4")
    void searchesByCityAndSortsByHourlyRate() {
        world.capacities.put("cheaper", ProviderCapacity.of(ReservationFixtures.terms("cheaper", AcceptancePolicy.INSTANT, 2000, 5000, 2, 1)));
        SearchProviders search = new SearchProviders(world.capacityRepository, world.clock, new Random(1));

        var response = search.search(new ProviderSearchRequest("Salak Tinggi", null, null, null, null));

        assertThat(response.providers()).extracting(p -> p.providerId()).containsExactly("cheaper", "kemas-home");
        assertThat(response.providers().get(0).acceptancePolicy()).isEqualTo("INSTANT");
        assertThat(response.providers().get(0).total()).isNull();
        assertThat(response.providers().get(1).hourlyRate()).isEqualTo(Money.ofSen(2500));
        assertThat(response.providers().get(1).travelFee()).isEqualTo(Money.ofSen(2000));
        assertThat(search.search(new ProviderSearchRequest("Shah Alam", Set.of(), null, null, null)).providers()).isEmpty();
    }

    @Test
    @Tag("SRCH-2")
    @Tag("SRCH-3")
    @Tag("SRCH-4")
    void searchesByJobsAndTimeAndShowsTheTotal() {
        world.now = at(7, 20, 0);
        SearchProviders search = new SearchProviders(world.capacityRepository, world.clock, new Random(1));

        var response = search.search(new ProviderSearchRequest("Salak Tinggi", Set.of("kitchen cleaning", "laundry folding"), at(12, 10, 0), 240L, 2));

        assertThat(response.providers()).singleElement().satisfies(p -> {
            assertThat(p.providerId()).isEqualTo("kemas-home");
            assertThat(p.total()).isEqualTo(Money.ofSen(22000));
        });
        assertThat(search.search(new ProviderSearchRequest("Salak Tinggi", Set.of("window cleaning"), null, null, null)).providers()).isEmpty();
        assertThat(search.search(new ProviderSearchRequest("Salak Tinggi", Set.of(), at(12, 16, 0), 240L, 2)).providers()).isEmpty();
    }

    @Test
    @Tag("RES-2")
    @Tag("RES-5")
    void offersOnlyStartTimesHoursAndHelpersCheckoutWouldAccept() {
        world.now = at(7, 20, 0);
        var viewer = new ViewAvailability(world.capacityRepository, world.clock);

        var all = viewer.view(new AvailabilityRequest("kemas-home", LocalDate.of(2026, 12, 12), 240, 2));
        assertThat(all.startTimes()).hasSize(25).startsWith(at(12, 8, 0)).endsWith(at(12, 14, 0));

        world.seedRequested();
        // Aisyah's 2 helpers are held 10:00-14:30: an hour for 2 helpers fits before (it must end 30 minutes early) or from 14:30.
        var afterAisyah = viewer.view(new AvailabilityRequest("kemas-home", LocalDate.of(2026, 12, 12), 60, 2));
        assertThat(afterAisyah.startTimes()).contains(at(12, 8, 30), at(12, 14, 30), at(12, 17, 0))
                .doesNotContain(at(12, 8, 45), at(12, 10, 0), at(12, 14, 15), at(12, 17, 15));
        assertThatThrownBy(() -> viewer.view(new AvailabilityRequest("nobody", LocalDate.of(2026, 12, 12), 240, 2))).isInstanceOf(ProviderNotFound.class);
    }

    // ---- checkout (RES-1 to RES-6, RES-8, RES-9) ---------------------------------------------------------------

    @Test
    @Tag("RES-6")
    @Tag("RES-8")
    void pricesAndPublishesCheckoutStartedWithSnapshot() {
        world.now = at(7, 19, 58);

        var response = checkoutStarter().start(standardRequest());

        assertThat(response.total()).isEqualTo(Money.ofSen(22000));
        assertThat(response.hoursFee()).isEqualTo(Money.ofSen(20000));
        assertThat(response.travelFee()).isEqualTo(Money.ofSen(2000));
        assertThat(response.baseCancellationFee()).isEqualTo(Money.ofSen(5000));
        Checkout saved = world.checkouts.get(response.checkoutId());
        assertThat(saved.customer().address()).isEqualTo("12 Jalan Salak, Salak Tinggi");
        assertThat(saved.terms()).isEqualTo(ReservationFixtures.kemasHome());
        assertThat(saved.startedAt()).isEqualTo(at(7, 19, 58));
        CheckoutStartedIE event = world.onlyPublished(CheckoutStartedIE.class);
        assertThat(event.checkoutId()).isEqualTo(response.checkoutId());
        assertThat(event.customerId()).isEqualTo("aisyah");
        assertThat(event.providerId()).isEqualTo("kemas-home");
        assertThat(event.total()).isEqualTo(Money.ofSen(22000));
        assertThat(event.platformFeeBasisPoints()).isEqualTo(1550);
        assertThat(event.occurredAt()).isEqualTo(at(7, 19, 58));
    }

    @Test
    @Tag("RES-9")
    void refusesWhenCustomerHasOverlappingReservation() {
        world.now = at(7, 19, 58);
        world.schedules.put("aisyah", CustomerSchedule.of("aisyah").add("other", new TimeInterval(at(12, 12, 0), at(12, 15, 0))));

        assertThatThrownBy(() -> checkoutStarter().start(standardRequest()))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("RES-9"));

        assertThat(world.checkouts).isEmpty();
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("RES-1")
    void refusesAnAddressInACityTheProviderDoesNotCoverAndSavesNothing() {
        world.now = at(7, 19, 58);
        world.profiles.put("aisyah", new CustomerProfile("aisyah", "Aisyah", "1 Jalan Shah", "Shah Alam", "", true));

        assertThatThrownBy(() -> checkoutStarter().start(standardRequest()))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("RES-1"));

        assertThat(world.checkouts).isEmpty();
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("CUS-3")
    void aCustomerWhoHasNotRegisteredOrVerifiedTheirPhoneCannotCheckOut() {
        world.now = at(7, 19, 58);
        world.profiles.put("aisyah", new CustomerProfile("aisyah", "Aisyah", "12 Jalan Salak", "Salak Tinggi", "", false));
        assertThatThrownBy(() -> checkoutStarter().start(standardRequest())).isInstanceOf(CustomerNotReady.class);

        world.profiles.clear();
        assertThatThrownBy(() -> checkoutStarter().start(standardRequest())).isInstanceOf(CustomerNotReady.class);
        assertThat(world.checkouts).isEmpty();
    }

    @Test
    @Tag("RES-1")
    void aProviderThatIsNotKnownCannotBeCheckedOutWith() {
        world.now = at(7, 19, 58);

        assertThatThrownBy(() -> checkoutStarter().start(new CheckoutStartRequest("aisyah", "nobody", Set.of("kitchen cleaning"), at(12, 10, 0), 240, 2)))
                .isInstanceOf(ProviderNotFound.class);
    }

    // ---- a confirmed payment becomes a reservation (RES-7, RES-10, RES-12 to RES-14) ----------------------------

    @Test
    @Tag("RES-7")
    @Tag("CAL-3")
    void createsRequestedReservationHoldingHelpers() {
        // Aisyah pays RM220 by FPX on Monday 20:00. Her reservation is Requested and Homa holds the RM220.
        world.now = at(7, 20, 0);
        Checkout checkout = seedCheckout("res-1", "aisyah", world.capacities.get("kemas-home"));

        paymentHandler().handle(confirmed("res-1"));

        Reservation reservation = world.reservations.get("res-1");
        assertThat(reservation.status()).isEqualTo(Reservation.Status.REQUESTED);
        assertThat(reservation.checkout()).isEqualTo(checkout);
        assertThat(reservation.requestedAt()).isEqualTo(at(7, 20, 0));
        assertThat(world.capacities.get("kemas-home").holds()).singleElement().satisfies(h -> {
            assertThat(h.reservationId()).isEqualTo("res-1");
            assertThat(h.helpers()).isEqualTo(2);
        });
        assertThat(world.schedules.get("aisyah").booked()).extracting(CustomerSchedule.Booked::reservationId).containsExactly("res-1");
    }

    @Test
    @Tag("RES-7")
    void publishesReservationRequested() {
        world.now = at(7, 20, 0);
        seedCheckout("res-1", "aisyah", world.capacities.get("kemas-home"));

        paymentHandler().handle(confirmed("res-1"));

        ReservationRequestedIE event = world.onlyPublished(ReservationRequestedIE.class);
        assertThat(event.reservationId()).isEqualTo("res-1");
        assertThat(event.customerId()).isEqualTo("aisyah");
        assertThat(event.providerId()).isEqualTo("kemas-home");
        assertThat(event.jobTime()).isEqualTo(SATURDAY_10_TO_14);
        assertThat(event.protectionWindowEnd()).isEqualTo(at(13, 14, 0));
        assertThat(event.reservedAtOnce()).isFalse();
        assertThat(event.occurredAt()).isEqualTo(at(7, 20, 0));
    }

    @Test
    @Tag("RES-12")
    void instantReservationIsReservedAndCustomerIsTold() {
        world.now = at(7, 20, 0);
        seedCheckout("res-1", "aisyah", ProviderCapacity.of(ReservationFixtures.terms("instant", AcceptancePolicy.INSTANT, 2500, 2000, 2, 1)));

        paymentHandler().handle(confirmed("res-1"));

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Reservation.Status.RESERVED);
        assertThat(world.notices).containsExactly("customer told reserved res-1");
        assertThat(world.onlyPublished(ReservationRequestedIE.class).reservedAtOnce()).isTrue();
    }

    @Test
    @Tag("RES-13")
    @Tag("RES-14")
    void requestNotifiesProviderWithAcceptanceDeadline() {
        world.now = at(7, 20, 0);
        seedCheckout("res-1", "aisyah", world.capacities.get("kemas-home"));

        paymentHandler().handle(confirmed("res-1"));

        assertThat(world.notices).containsExactly("provider told of request res-1");
        assertThat(world.reservations.get("res-1").acceptanceDeadline()).isEqualTo(at(8, 20, 0));
    }

    @Test
    @Tag("RES-10")
    void paymentThatNoLongerFitsPublishesCheckoutRejected() {
        // Aisyah and Mei both pay for 2 helpers on Saturday 10:00. Aisyah's confirms first: Mei gets RM220 back straight away.
        world.now = at(7, 20, 1);
        ProviderCapacity capacity = world.capacities.get("kemas-home");
        seedCheckout("aisyah-checkout", "aisyah", capacity);
        seedCheckout("mei-checkout", "mei", capacity);

        paymentHandler().handle(confirmed("aisyah-checkout"));
        world.now = at(7, 20, 2);
        paymentHandler().handle(confirmed("mei-checkout"));

        assertThat(world.reservations).containsOnlyKeys("aisyah-checkout");
        CheckoutRejectedIE rejected = world.onlyPublished(CheckoutRejectedIE.class);
        assertThat(rejected.checkoutId()).isEqualTo("mei-checkout");
        assertThat(rejected.customerId()).isEqualTo("mei");
        assertThat(rejected.reason()).contains("CAL-3");
        assertThat(world.notices).as("Payment, not Reservation, tells the customer about the refund").containsExactly("provider told of request aisyah-checkout");
        assertThat(world.published(ReservationRequestedIE.class)).hasSize(1);
        assertThat(world.capacities.get("kemas-home").holds()).hasSize(1);
        assertThat(world.schedules).doesNotContainKey("mei");
    }

    @Test
    @Tag("RES-9")
    void aCustomerWhoNowHasAnOverlappingReservationIsRefunded() {
        world.now = at(7, 20, 0);
        seedCheckout("res-1", "aisyah", world.capacities.get("kemas-home"));
        world.schedules.put("aisyah", CustomerSchedule.of("aisyah").add("other", new TimeInterval(at(12, 12, 0), at(12, 15, 0))));

        paymentHandler().handle(confirmed("res-1"));

        assertThat(world.reservations).isEmpty();
        assertThat(world.onlyPublished(CheckoutRejectedIE.class).reason()).contains("RES-9");
        assertThat(world.capacities.get("kemas-home").holds()).isEmpty();
    }

    @Test
    @Tag("RES-11")
    void aPaymentThatIsConfirmedTwiceOrForAnUnknownCheckoutCreatesNothingMore() {
        world.now = at(7, 20, 0);
        seedCheckout("res-1", "aisyah", world.capacities.get("kemas-home"));

        paymentHandler().handle(confirmed("res-1"));
        paymentHandler().handle(confirmed("res-1"));
        paymentHandler().handle(confirmed("unknown"));

        assertThat(world.reservations).hasSize(1);
        assertThat(world.published(ReservationRequestedIE.class)).hasSize(1);
        assertThat(world.published(CheckoutRejectedIE.class)).isEmpty();
        assertThat(world.capacities.get("kemas-home").holds()).hasSize(1);
    }

    @Test
    @Tag("RES-10")
    void aPaymentForAProviderThatIsNoLongerKnownIsRefunded() {
        world.now = at(7, 20, 0);
        seedCheckout("res-1", "aisyah", world.capacities.get("kemas-home"));
        world.capacities.clear();

        paymentHandler().handle(confirmed("res-1"));

        assertThat(world.reservations).isEmpty();
        assertThat(world.onlyPublished(CheckoutRejectedIE.class).checkoutId()).isEqualTo("res-1");
    }
}
