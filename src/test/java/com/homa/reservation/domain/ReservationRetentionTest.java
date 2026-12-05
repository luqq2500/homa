package com.homa.reservation.domain;

import static com.homa.reservation.domain.Scenes.MONDAY_20_00;
import static com.homa.reservation.domain.Scenes.saturdayAt;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A reservation keeps the customer's address, arrival note and photos until twelve months after its Protection Window ends. */
class ReservationRetentionTest {

    private static final ProviderTerms PROVIDER = ProviderTermsBuilder.kemasHome().build();
    /** The Protection Window ends on Sunday 13 December 2026 at 14:00 Malaysian time. */
    private static final Instant TWELVE_MONTHS_LATER = Instant.parse("2027-12-13T06:00:00Z");

    private static Reservation completedReservation() {
        Reservation reservation = Reservation.request(Scenes.aisyahsCheckout(), PROVIDER, MONDAY_20_00);
        reservation.accept(MONDAY_20_00.plus(Duration.ofHours(2)));
        reservation.complete(saturdayAt(14, 0), List.of("photos/kitchen-after"));
        return reservation;
    }

    @Test
    void reservationDataIsAnonymisedTwelveMonthsAfterTheProtectionWindow() {
        Reservation reservation = completedReservation();
        String city = reservation.checkout().address().city();

        boolean cleared = reservation.anonymise(TWELVE_MONTHS_LATER, false);

        assertThat(cleared).isTrue();
        assertThat(reservation.checkout().address().address()).isEqualTo(HomeAddress.REMOVED);
        assertThat(reservation.checkout().address().arrivalNote()).isEqualTo(HomeAddress.REMOVED);
        assertThat(reservation.checkout().address().city()).isEqualTo(city);
        assertThat(reservation.afterPhotos()).isEmpty();
        assertThat(reservation.id()).isNotNull();
        assertThat(reservation.total().sen()).isPositive();
        assertThat(reservation.status()).isEqualTo(ReservationStatus.COMPLETED);
    }

    @Test
    void nothingIsClearedBeforeTwelveMonthsAfterTheProtectionWindow() {
        Reservation reservation = completedReservation();

        boolean cleared = reservation.anonymise(TWELVE_MONTHS_LATER.minusSeconds(1), false);

        assertThat(cleared).isFalse();
        assertThat(reservation.isAnonymised()).isFalse();
        assertThat(reservation.afterPhotos()).containsExactly("photos/kitchen-after");
    }

    @Test
    void anonymiserSkipsAReservationWithAnOpenReport() {
        Reservation reservation = completedReservation();

        boolean cleared = reservation.anonymise(TWELVE_MONTHS_LATER.plus(Duration.ofDays(30)), true);

        assertThat(cleared).isFalse();
        assertThat(reservation.isAnonymised()).isFalse();
        assertThat(reservation.afterPhotos()).isNotEmpty();
    }

    @Test
    void aReservationIsAnonymisedOnlyOnce() {
        Reservation reservation = completedReservation();
        reservation.anonymise(TWELVE_MONTHS_LATER, false);

        assertThat(reservation.anonymise(TWELVE_MONTHS_LATER.plusSeconds(1), false)).isFalse();
    }

    @Test
    void anEndedReservationIsAnonymisedWhenItsCustomerIsDeleted() {
        Reservation reservation = completedReservation();

        assertThat(reservation.anonymiseForDeletedCustomer()).isTrue();

        assertThat(reservation.isAnonymised()).isTrue();
        assertThat(reservation.afterPhotos()).isEmpty();
        assertThat(reservation.anonymiseForDeletedCustomer()).isFalse();
    }

    @Test
    void anOpenReservationKeepsItsAddressWhenItsCustomerIsDeleted() {
        Reservation reservation = Reservation.request(Scenes.aisyahsCheckout(), PROVIDER, MONDAY_20_00);
        reservation.accept(MONDAY_20_00.plus(Duration.ofHours(2)));

        assertThat(reservation.anonymiseForDeletedCustomer()).isFalse();
        assertThat(reservation.isAnonymised()).isFalse();
    }

    @Test
    void personalDataExpiresTwelveMonthsAfterTheProtectionWindowEnds() {
        assertThat(completedReservation().personalDataExpiresAt()).isEqualTo(TWELVE_MONTHS_LATER);
    }
}
