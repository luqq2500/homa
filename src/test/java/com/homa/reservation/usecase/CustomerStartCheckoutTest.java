package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CheckoutStartedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderTermsBuilder;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.domain.exception.CannotReserve;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import com.homa.reservation.usecase.dto.StartCheckoutRequest;
import com.homa.reservation.usecase.dto.StartCheckoutResponse;
import com.homa.reservation.usecase.exception.CustomerNotRegistered;
import com.homa.reservation.usecase.exception.ProviderNotFound;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CustomerStartCheckoutTest {

    private final ReservationWorld world = new ReservationWorld();

    @Test
    @Tag("RES-3")
    void theCustomerPicksKitchenCleaningAndLaundryFoldingOnSaturdayAtTenForFourHoursWithTwoHelpers() {
        StartCheckoutResponse response = world.theCustomerStartsHerCheckout();

        Checkout checkout = world.checkouts.find(new ReservationId(response.checkoutId())).orElseThrow();
        assertThat(checkout.customerId()).isEqualTo(Scenes.aisyah().id());
        assertThat(checkout.providerId()).isEqualTo(ReservationWorld.KEMAS_HOME);
        assertThat(checkout.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
        assertThat(checkout.job()).isEqualTo(Scenes.saturday(10, 14));
        assertThat(checkout.terms().helpers()).isEqualTo(2);
        assertThat(response.jobStart()).isEqualTo(Scenes.saturdayAt(10, 0));
        assertThat(response.jobEnd()).isEqualTo(Scenes.saturdayAt(14, 0));
    }

    @Test
    @Tag("RES-3")
    void theCheckoutUsesTheAddressOnTheCustomersProfile() {
        world.theCustomerStartsHerCheckout();

        assertThat(world.checkouts.only().address()).isEqualTo(Scenes.aisyah().address());
    }

    @Test
    @Tag("RES-3")
    void aCheckoutWithoutAJobIsNotStarted() {
        StartCheckoutRequest noJobs = new StartCheckoutRequest(
                ReservationWorld.AISYAH, "kemas-home", Set.of(), Scenes.SATURDAY, LocalTime.of(10, 0), 240, 2);

        assertThatThrownBy(() -> world.startCheckout.startCheckout(noJobs))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Choose at least one job");
        assertThat(world.checkouts.count()).isZero();
    }

    @Test
    @Tag("RES-7")
    void theTotalIsTheRateTimesTheHoursTimesTheHelpersPlusTheTravelFee() {
        StartCheckoutResponse response = world.theCustomerStartsHerCheckout();

        assertThat(response.totalSen()).isEqualTo(Money.ofRinggit(220).sen());
        assertThat(world.checkouts.only().total()).isEqualTo(Money.ofRinggit(220));
    }

    @Test
    @Tag("RES-7")
    void startingCheckoutPublishesTheAmountToPay() {
        StartCheckoutResponse response = world.theCustomerStartsHerCheckout();

        List<CheckoutStartedIE> told = world.publisher.published(CheckoutStartedIE.class);
        assertThat(told).hasSize(1);
        assertThat(told.get(0).checkoutId()).isEqualTo(response.checkoutId());
        assertThat(told.get(0).customerId()).isEqualTo(Scenes.aisyah().id().value());
        assertThat(told.get(0).customerAccount()).isEqualTo(Scenes.aisyah().account());
        assertThat(told.get(0).amount()).isEqualTo(Money.ofRinggit(220));
        assertThat(told.get(0).occurredAt()).isEqualTo(world.clock.instant());
        assertThat(told.get(0).eventId()).isNotBlank();
    }

    @Test
    @Tag("RES-7")
    void aCheckoutHoldsNoTimeUntilItIsPaid() {
        world.theCustomerStartsHerCheckout();
        world.theCustomerStartsHerCheckout();

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).isEmpty();
        assertThat(world.customerSchedules.load(Scenes.aisyah().id()).held()).isEmpty();
        assertThat(world.reservations.count()).isZero();
    }

    @Test
    @Tag("RES-4")
    void aCheckoutOutsideTheProvidersWorkingHoursIsNotStarted() {
        assertThatThrownBy(() -> world.startsACheckout(Scenes.aisyah(), ReservationWorld.KEMAS_HOME, 16, 4, 2))
                .isInstanceOf(CannotReserve.class)
                .hasMessage("The provider does not work at that time");
        assertThat(world.checkouts.count()).isZero();
    }

    @Test
    @Tag("RES-4")
    void aCheckoutDuringATimeTheProviderIsBusyElsewhereIsNotStarted() {
        var schedule = world.providerSchedules.load(ReservationWorld.KEMAS_HOME);
        schedule.updateBusy(world.clock.instant(), List.of(Scenes.saturday(9, 11)));
        world.providerSchedules.save(schedule);

        assertThatThrownBy(world::theCustomerStartsHerCheckout)
                .isInstanceOf(CannotReserve.class)
                .hasMessage("The provider is busy at that time");
    }

    @Test
    @Tag("RES-5")
    void aCheckoutThatStartsSoonerThanTheProvidersMinimumNoticeIsNotStarted() {
        world.clock.advance(Duration.ofDays(4).plusHours(12).plusMinutes(30)); // Saturday 08:30

        assertThatThrownBy(() -> world.startsACheckout(Scenes.aisyah(), ReservationWorld.KEMAS_HOME, 10, 4, 2))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider needs at least 120 minutes of notice");
    }

    @Test
    @Tag("RES-6")
    void aCheckoutShorterThanTheProvidersMinimumDurationIsNotStarted() {
        StartCheckoutRequest fortyFiveMinutes = new StartCheckoutRequest(
                ReservationWorld.AISYAH,
                "kemas-home",
                Set.of("kitchen cleaning"),
                Scenes.SATURDAY,
                LocalTime.of(10, 0),
                45,
                1);

        assertThatThrownBy(() -> world.startCheckout.startCheckout(fortyFiveMinutes))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider takes reservations of at least 60 minutes");
    }

    @Test
    @Tag("RES-6")
    void aCheckoutThatIsNotWholeFifteenMinuteStepsIsNotStarted() {
        StartCheckoutRequest oneHourTenMinutes = new StartCheckoutRequest(
                ReservationWorld.AISYAH,
                "kemas-home",
                Set.of("kitchen cleaning"),
                Scenes.SATURDAY,
                LocalTime.of(10, 0),
                70,
                1);

        assertThatThrownBy(() -> world.startCheckout.startCheckout(oneHourTenMinutes))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("A reservation lasts a whole number of 15-minute steps");
    }

    @Test
    @Tag("RES-10")
    void aCheckoutBeforeTheEndOfAnotherReservationPlusTheBufferIsNotStarted() {
        world.theCustomerPays();

        assertThatThrownBy(() -> world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 14, 2, 1))
                .isInstanceOf(CannotReserve.class)
                .hasMessage("The provider already has a reservation at that time");
        assertThat(world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 15, 2, 1)).isNotNull();
    }

    @Test
    @Tag("RES-11")
    void aCustomerWhoAlreadyHasAReservationAtThatTimeCannotStartAnotherCheckout() {
        ProviderId cyberjayaCare = new ProviderId("cyberjaya-care");
        world.theProviderAnnounces(ProviderTermsBuilder.kemasHome().named("cyberjaya-care", "GOOGLE:google-rina"));
        world.theCustomerPays();

        assertThatThrownBy(() -> world.startsACheckout(Scenes.aisyah(), cyberjayaCare, 12, 2, 1))
                .isInstanceOf(CannotReserve.class)
                .hasMessage("You already have a reservation that overlaps that time");
    }

    @Test
    @Tag("RES-9")
    void theCheckoutKeepsTheRateItWasPricedAtWhenTheProviderRaisesItLater() {
        String checkoutId = world.theCustomerStartsHerCheckout().checkoutId();
        world.providerTerms.save(ProviderTermsBuilder.kemasHome().rate(Money.ofRinggit(30)).build());

        assertThat(world.checkouts.find(new ReservationId(checkoutId)).orElseThrow().total())
                .isEqualTo(Money.ofRinggit(220));
        assertThat(world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 15, 2, 2).totalSen())
                .isEqualTo(Money.ofRinggit(140).sen());
    }

    @Test
    @Tag("RES-1")
    void aPersonWhoIsNotARegisteredCustomerCannotStartACheckout() {
        StartCheckoutRequest stranger = new StartCheckoutRequest(
                "GOOGLE:nobody", "kemas-home", Set.of("kitchen cleaning"), Scenes.SATURDAY, LocalTime.of(10, 0), 240, 2);

        assertThatThrownBy(() -> world.startCheckout.startCheckout(stranger))
                .isInstanceOf(CustomerNotRegistered.class)
                .hasMessage("Register as a customer before you reserve");
    }

    @Test
    @Tag("RES-3")
    void aCheckoutForAProviderHomaDoesNotKnowIsNotStarted() {
        StartCheckoutRequest unknown = new StartCheckoutRequest(
                ReservationWorld.AISYAH, "nobody", Set.of("kitchen cleaning"), Scenes.SATURDAY, LocalTime.of(10, 0), 240, 2);

        assertThatThrownBy(() -> world.startCheckout.startCheckout(unknown))
                .isInstanceOf(ProviderNotFound.class)
                .hasMessage("There is no provider nobody");
    }
}
