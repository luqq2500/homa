package com.homa.feedback.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.feedback.domain.exception.RatingRuleViolation;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CompletedReservationTest {

    private static final Instant DONE = Instant.parse("2026-12-12T06:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-12T09:00:00Z");

    private static CompletedReservation completed() {
        return CompletedReservation.completed(
                new ReservationId("reservation-1"),
                new CustomerId("customer-1"),
                "GOOGLE:google-customer",
                "GOOGLE:google-provider",
                DONE);
    }

    @Test
    @Tag("RATE-1")
    void theCustomerAndTheProviderEachRateHomaWithStarsAndAnOptionalComment() {
        CompletedReservation reservation = completed();

        HomaRating byCustomer = reservation.rate(Party.CUSTOMER, 4, " Easy to reserve, but I wanted to see the helpers first. ", LATER);
        HomaRating byProvider = reservation.rate(Party.PROVIDER, 5, null, LATER);

        assertThat(byCustomer.stars()).isEqualTo(4);
        assertThat(byCustomer.comment()).contains("Easy to reserve, but I wanted to see the helpers first.");
        assertThat(byCustomer.reservationId()).isEqualTo(new ReservationId("reservation-1"));
        assertThat(byCustomer.party()).isEqualTo(Party.CUSTOMER);
        assertThat(byCustomer.ratedAt()).isEqualTo(LATER);
        assertThat(byProvider.comment()).isEmpty();
        assertThat(reservation.ratings()).containsExactlyInAnyOrder(byCustomer, byProvider);
    }

    @Test
    @Tag("RATE-1")
    void eachPartyRatesHomaOncePerReservation() {
        CompletedReservation reservation = completed();
        reservation.rate(Party.CUSTOMER, 4, null, LATER);

        assertThatThrownBy(() -> reservation.rate(Party.CUSTOMER, 5, "Changed my mind", LATER))
                .isInstanceOf(RatingRuleViolation.class)
                .hasMessage("You have rated Homa for this reservation already");

        assertThat(reservation.ratings()).singleElement().extracting(HomaRating::stars).isEqualTo(4);
        assertThat(reservation.rate(Party.PROVIDER, 5, null, LATER).stars()).isEqualTo(5);
    }

    @Test
    @Tag("RATE-1")
    void starsMustBeOneToFive() {
        CompletedReservation reservation = completed();

        for (int stars : new int[] {0, 6, -1}) {
            assertThatThrownBy(() -> reservation.rate(Party.CUSTOMER, stars, null, LATER))
                    .isInstanceOf(RatingRuleViolation.class)
                    .hasMessage("Rate Homa from 1 to 5 stars");
        }
        assertThat(reservation.ratings()).isEmpty();
        assertThat(reservation.rate(Party.CUSTOMER, 1, null, LATER).stars()).isEqualTo(1);
        assertThat(reservation.rate(Party.PROVIDER, 5, null, LATER).stars()).isEqualTo(5);
    }

    @Test
    @Tag("RATE-1")
    void aBlankCommentIsNoComment() {
        assertThat(completed().rate(Party.CUSTOMER, 3, "   ", LATER).comment()).isEmpty();
    }

    @Test
    @Tag("RATE-1")
    void anAccountIsTheCustomerOrTheProviderOfTheReservationAndNoOneElse() {
        CompletedReservation reservation = completed();

        assertThat(reservation.partyOf("GOOGLE:google-customer")).contains(Party.CUSTOMER);
        assertThat(reservation.partyOf("GOOGLE:google-provider")).contains(Party.PROVIDER);
        assertThat(reservation.partyOf("GOOGLE:google-helper")).isEmpty();
        assertThat(reservation.partyOf(null)).isEmpty();
    }

    @Test
    @Tag("RATE-1")
    void aCustomerWhoseDataWasErasedBeforeTheJobCompletedCannotRate() {
        CompletedReservation reservation = CompletedReservation.completed(
                new ReservationId("reservation-1"), new CustomerId("customer-1"), null, "GOOGLE:google-provider", DONE);

        assertThat(reservation.customerAccount()).isEmpty();
        assertThat(reservation.partyOf(null)).isEmpty();
        assertThat(reservation.partyOf("GOOGLE:google-provider")).contains(Party.PROVIDER);
    }

    @Test
    @Tag("RATE-1")
    void erasingTheCustomerKeepsTheStarsAndDropsTheWordsAndTheAccount() {
        CompletedReservation reservation = completed();
        reservation.rate(Party.CUSTOMER, 2, "The helpers were late", LATER);
        reservation.rate(Party.PROVIDER, 5, "Lovely home", LATER);

        reservation.eraseCustomer();

        assertThat(reservation.customerAccount()).isEmpty();
        assertThat(reservation.partyOf("GOOGLE:google-customer")).isEmpty();
        assertThat(reservation.ratings())
                .extracting(HomaRating::party, HomaRating::stars, rating -> rating.comment().orElse(""))
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(Party.CUSTOMER, 2, ""),
                        org.assertj.core.groups.Tuple.tuple(Party.PROVIDER, 5, "Lovely home"));
    }

    @Test
    @Tag("RATE-1")
    void erasingACustomerWhoNeverRatedChangesNoRating() {
        CompletedReservation reservation = completed();
        reservation.rate(Party.PROVIDER, 5, "Lovely home", LATER);

        reservation.eraseCustomer();

        assertThat(reservation.ratings()).singleElement().extracting(rating -> rating.comment().orElse("")).isEqualTo("Lovely home");
    }

    @Test
    @Tag("RATE-1")
    void aStoredReservationComesBackWithItsRatings() {
        HomaRating stored = HomaRating.restore(new ReservationId("reservation-1"), Party.CUSTOMER, 4, "Good", LATER);

        CompletedReservation reservation = CompletedReservation.restore(
                new ReservationId("reservation-1"),
                new CustomerId("customer-1"),
                "GOOGLE:google-customer",
                "GOOGLE:google-provider",
                DONE,
                List.of(stored));

        assertThat(reservation.ratings()).containsExactly(stored);
        assertThat(reservation.customerId()).isEqualTo(new CustomerId("customer-1"));
        assertThat(reservation.providerAccount()).isEqualTo("GOOGLE:google-provider");
        assertThat(reservation.completedAt()).isEqualTo(DONE);
        assertThatThrownBy(() -> reservation.rate(Party.CUSTOMER, 5, null, LATER)).isInstanceOf(RatingRuleViolation.class);
    }

    @Test
    @Tag("RATE-1")
    void aCompletedReservationKnowsTheAccountsOfItsCustomerAndItsProvider() {
        CompletedReservation reservation = completed();

        assertThat(reservation.customerAccount()).contains("GOOGLE:google-customer");
        assertThat(reservation.providerAccount()).isEqualTo("GOOGLE:google-provider");
    }
}
