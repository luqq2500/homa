package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderTermsBuilder;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.exception.CheckoutNotFound;
import com.homa.reservation.usecase.ie.HandlePaymentConfirmedIE;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HandlePaymentConfirmedIETest {

    private final ReservationWorld world = new ReservationWorld();

    private List<CheckoutRejectedIE> rejections() {
        return world.publisher.published(CheckoutRejectedIE.class);
    }

    @Test
    @Tag("RES-8")
    void aisyahPaysOnMondayAtTwentyHundredAndHerReservationIsRequested() {
        String checkoutId = world.aisyahPays();

        Reservation reservation = world.reservation(checkoutId);
        assertThat(reservation.status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(reservation.requestedAt()).isEqualTo(Scenes.MONDAY_20_00);
        assertThat(reservation.total()).isEqualTo(Money.ofRinggit(220));
        assertThat(rejections()).isEmpty();
    }

    @Test
    @Tag("SETUP-8")
    void kemasHomeIsToldAisyahsReservationExistsWithItsPartiesAndTime() {
        String checkoutId = world.aisyahPays();

        List<ReservationRequestedIE> requested = world.publisher.published(ReservationRequestedIE.class);
        assertThat(requested).hasSize(1);
        ReservationRequestedIE event = requested.get(0);
        assertThat(event.reservationId()).isEqualTo(checkoutId);
        assertThat(event.customerId()).isEqualTo("aisyah-1");
        assertThat(event.providerId()).isEqualTo(ReservationWorld.KEMAS_HOME.value());
        assertThat(event.jobStart()).isEqualTo(Scenes.saturdayAt(10, 0));
        assertThat(event.jobEnd()).isEqualTo(Scenes.saturdayAt(14, 0));
        assertThat(event.protectionWindowEnd()).isEqualTo(Scenes.saturdayAt(14, 0).plus(Duration.ofHours(24)));
        assertThat(event.occurredAt()).isEqualTo(world.clock.instant());
        assertThat(event.eventId()).isNotBlank();
    }

    @Test
    @Tag("SETUP-8")
    void aRejectedCheckoutOrAConfirmationToldAgainIsNoNewReservationToTell() {
        String aisyahsCheckout = world.aisyahStartsHerCheckout().checkoutId();
        String meisCheckout = world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 10, 4, 2).checkoutId();

        world.paymentIsConfirmed(aisyahsCheckout);
        world.paymentIsConfirmed(meisCheckout);
        world.paymentIsConfirmed(aisyahsCheckout);

        assertThat(world.publisher.published(ReservationRequestedIE.class))
                .extracting(ReservationRequestedIE::reservationId)
                .containsExactly(aisyahsCheckout);
    }

    @Test
    @Tag("RES-8")
    void theReservationHasTheSameIdAsTheCheckoutItCameFrom() {
        String checkoutId = world.aisyahPays();

        assertThat(world.reservation(checkoutId).id().value()).isEqualTo(checkoutId);
        assertThat(world.reservation(checkoutId).checkout()).isSameAs(world.checkouts.only());
    }

    @Test
    @Tag("RES-14")
    void aPaidCheckoutAtAProviderWhoTakesReservationsInstantIsReservedAtOnce() {
        world.kemasHomeAnnounces(ProviderTermsBuilder.kemasHome().instant());
        String checkoutId = world.aisyahPays();

        assertThat(world.reservation(checkoutId).status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    @Tag("RES-16")
    void aRequestMustBeAnsweredWithinTwentyFourHoursOfTheRequest() {
        String checkoutId = world.aisyahPays();

        assertThat(world.reservation(checkoutId).acceptanceDeadline())
                .contains(Scenes.MONDAY_20_00.plus(Duration.ofHours(24)));
    }

    @Test
    @Tag("RES-10")
    void theReservationBlocksTheProviderFromTheJobStartUntilTheJobEndPlusTheBuffer() {
        String checkoutId = world.aisyahPays();

        var held = world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held();
        assertThat(held).hasSize(1);
        assertThat(held.values().iterator().next().start()).isEqualTo(Scenes.saturdayAt(10, 0));
        assertThat(held.values().iterator().next().end()).isEqualTo(Scenes.saturdayAt(14, 30));
        assertThat(world.reservation(checkoutId).id()).isEqualTo(held.keySet().iterator().next());
    }

    @Test
    @Tag("RES-11")
    void theReservationBlocksAisyahForTheJobTime() {
        world.aisyahPays();

        var held = world.customerSchedules.load(Scenes.aisyah().id()).held();
        assertThat(held.values()).containsExactly(Scenes.saturday(10, 14));
    }

    @Test
    @Tag("RES-12")
    void meiPaysForTheSameTimeAfterAisyahAndMeiIsRejectedAndToldToBeRefundedInFull() {
        String aisyahsCheckout = world.aisyahStartsHerCheckout().checkoutId();
        String meisCheckout = world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 10, 4, 2).checkoutId();

        world.paymentIsConfirmed(aisyahsCheckout);
        world.paymentIsConfirmed(meisCheckout);

        assertThat(world.reservation(aisyahsCheckout).status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(world.reservations.find(new ReservationId(meisCheckout))).isEmpty();
        assertThat(rejections()).hasSize(1);
        assertThat(rejections().get(0).checkoutId()).isEqualTo(meisCheckout);
        assertThat(rejections().get(0).reason()).isEqualTo("SLOT_TAKEN");
        assertThat(rejections().get(0).occurredAt()).isEqualTo(world.clock.instant());
        assertThat(rejections().get(0).eventId()).isNotBlank();
    }

    @Test
    @Tag("RES-12")
    void theFirstConfirmedPaymentWinsWhoeverStartedTheirCheckoutFirst() {
        String aisyahsCheckout = world.aisyahStartsHerCheckout().checkoutId();
        String meisCheckout = world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 10, 4, 2).checkoutId();

        world.paymentIsConfirmed(meisCheckout);
        world.paymentIsConfirmed(aisyahsCheckout);

        assertThat(world.reservation(meisCheckout).status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(rejections()).extracting(CheckoutRejectedIE::checkoutId).containsExactly(aisyahsCheckout);
    }

    @Test
    @Tag("RES-12")
    void aRejectedCheckoutKeepsNoTimeAndNoReservation() {
        String meisCheckout = world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 12, 2, 1).checkoutId();
        world.aisyahPays();

        world.paymentIsConfirmed(meisCheckout);

        assertThat(world.reservations.count()).isEqualTo(1);
        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).hasSize(1);
        assertThat(world.customerSchedules.load(Scenes.mei().id()).held()).isEmpty();
    }

    @Test
    @Tag("RES-12")
    void aCheckoutPaidAfterTheProviderStoppedBeingReservableIsRejectedAndToldToBeRefunded() {
        String checkoutId = world.aisyahStartsHerCheckout().checkoutId();
        world.providerTerms.save(ProviderTermsBuilder.kemasHome().notReservable().build());

        world.paymentIsConfirmed(checkoutId);

        assertThat(world.reservations.count()).isZero();
        assertThat(rejections()).extracting(CheckoutRejectedIE::reason).containsExactly("NOT_RESERVABLE");
    }

    @Test
    @Tag("RES-12")
    void aCheckoutPaidAfterTheCalendarFilledTheTimeIsRejectedAndToldToBeRefunded() {
        String checkoutId = world.aisyahStartsHerCheckout().checkoutId();
        var schedule = world.providerSchedules.load(ReservationWorld.KEMAS_HOME);
        schedule.updateBusy(world.clock.instant(), List.of(Scenes.saturday(11, 12)));
        world.providerSchedules.save(schedule);

        world.paymentIsConfirmed(checkoutId);

        assertThat(world.reservations.count()).isZero();
        assertThat(rejections()).extracting(CheckoutRejectedIE::reason).containsExactly("SLOT_TAKEN");
    }

    @Test
    @Tag("RES-12")
    void aCheckoutForAProviderHomaNoLongerKnowsIsRejectedAsNotReservable() {
        String checkoutId = world.aisyahStartsHerCheckout().checkoutId();
        HandlePaymentConfirmedIE withoutTheProvider = new HandlePaymentConfirmedIE(
                world.checkouts,
                world.reservations,
                new InMemoryProviderTerms(),
                world.providerSchedules,
                world.customerSchedules,
                world.publisher,
                world.clock);

        withoutTheProvider.handle(new PaymentConfirmedIE(
                UUID.randomUUID().toString(), world.clock.instant(), checkoutId, world.clock.instant()));

        assertThat(world.reservations.count()).isZero();
        assertThat(rejections()).extracting(CheckoutRejectedIE::reason).containsExactly("NOT_RESERVABLE");
    }

    @Test
    @Tag("RES-11")
    void aisyahPayingForTwoOverlappingCheckoutsIsReservedForTheFirstAndRejectedForTheSecond() {
        world.kemasHomeAnnounces(ProviderTermsBuilder.kemasHome().named("cyberjaya-care", "GOOGLE:google-rina"));
        String atKemasHome = world.aisyahStartsHerCheckout().checkoutId();
        String atCyberjayaCare = world.startsACheckout(
                        Scenes.aisyah(), new ProviderId("cyberjaya-care"), 12, 2, 1)
                .checkoutId();

        world.paymentIsConfirmed(atKemasHome);
        world.paymentIsConfirmed(atCyberjayaCare);

        assertThat(world.reservation(atKemasHome).status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(rejections()).extracting(CheckoutRejectedIE::checkoutId).containsExactly(atCyberjayaCare);
        assertThat(rejections()).extracting(CheckoutRejectedIE::reason).containsExactly("CUSTOMER_BUSY");
        assertThat(world.providerSchedules.load(new ProviderId("cyberjaya-care")).held())
                .isEmpty();
    }

    @Test
    @Tag("RES-13")
    void aSecondConfirmationOfTheSameCheckoutChangesNothing() {
        String checkoutId = world.aisyahPays();
        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, checkoutId));

        world.paymentIsConfirmed(checkoutId);

        assertThat(world.reservations.count()).isEqualTo(1);
        assertThat(world.reservation(checkoutId).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(rejections()).isEmpty();
    }

    @Test
    @Tag("RES-8")
    void aPaymentForACheckoutReservationNeverStartedIsAProblemToLookInto() {
        assertThatThrownBy(() -> world.paymentIsConfirmed("no-such-checkout"))
                .isInstanceOf(CheckoutNotFound.class)
                .hasMessage("There is no checkout no-such-checkout");
    }

    @Test
    @Tag("RES-5")
    void aCheckoutPaidSoLateThatTheMinimumNoticeIsGoneIsRejectedAndToldToBeRefunded() {
        String checkoutId = world.aisyahStartsHerCheckout().checkoutId();
        world.clock.advance(Duration.ofDays(4).plusHours(12).plusMinutes(30)); // Saturday 08:30, 1h30 before the job

        world.paymentIsConfirmed(checkoutId);

        assertThat(world.reservations.count()).isZero();
        assertThat(rejections()).extracting(CheckoutRejectedIE::reason).containsExactly("NOT_RESERVABLE");
    }
}
