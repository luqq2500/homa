package com.homa.feedback.usecase;

import static com.homa.feedback.usecase.FeedbackWorld.CUSTOMER;
import static com.homa.feedback.usecase.FeedbackWorld.PROVIDER;
import static com.homa.feedback.usecase.FeedbackWorld.RESERVATION;
import static com.homa.feedback.usecase.FeedbackWorld.STRANGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.feedback.domain.exception.RatingRuleViolation;
import com.homa.feedback.usecase.dto.RateHomaRequest;
import com.homa.feedback.usecase.dto.RateHomaResponse;
import com.homa.feedback.usecase.exception.ReservationNotFound;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The customer and the provider rate Homa after the job is Completed. */
class PartyRateHomaTest {

    private final FeedbackWorld world = new FeedbackWorld();

    @Test
    @Tag("RATE-1")
    void theCustomerAndTheProviderEachRateHomaOncePerReservation() {
        world.theJobIsMarkedCompleted(RESERVATION);
        world.clock.advance(Duration.ofHours(2));

        RateHomaResponse byCustomer = world.rate.rate(new RateHomaRequest(
                CUSTOMER, RESERVATION, 4, "Easy to reserve, but I wanted to see the helpers first."));
        RateHomaResponse byProvider = world.rate.rate(new RateHomaRequest(PROVIDER, RESERVATION, 5, null));

        assertThat(byCustomer).isEqualTo(new RateHomaResponse(RESERVATION, "CUSTOMER", 4));
        assertThat(byProvider).isEqualTo(new RateHomaResponse(RESERVATION, "PROVIDER", 5));
        assertThat(world.read.read().ratings())
                .extracting(rating -> rating.party() + ":" + rating.stars())
                .containsExactlyInAnyOrder("CUSTOMER:4", "PROVIDER:5");
    }

    @Test
    @Tag("RATE-1")
    void ratingBeforeCompletionIsRefused() {
        assertThatThrownBy(() -> world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 4, null)))
                .isInstanceOf(ReservationNotFound.class)
                .hasMessage("There is no Completed reservation reservation-1 of yours to rate");
        assertThat(world.read.read().ratings()).isEmpty();
    }

    @Test
    @Tag("RATE-1")
    void eachPartyRatesHomaOncePerReservation() {
        world.theJobIsMarkedCompleted(RESERVATION);
        world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 4, null));

        assertThatThrownBy(() -> world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 5, "Again")))
                .isInstanceOf(RatingRuleViolation.class);
        assertThat(world.rate.rate(new RateHomaRequest(PROVIDER, RESERVATION, 5, null)).party()).isEqualTo("PROVIDER");
        assertThat(world.read.read().ratings()).hasSize(2);
    }

    @Test
    @Tag("RATE-1")
    void onlyThePartiesOfACompletedReservationCanRate() {
        world.theJobIsMarkedCompleted(RESERVATION);

        assertThatThrownBy(() -> world.rate.rate(new RateHomaRequest(STRANGER, RESERVATION, 5, null)))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> world.rate.rate(new RateHomaRequest(null, RESERVATION, 5, null)))
                .isInstanceOf(ReservationNotFound.class);
        assertThat(world.read.read().ratings()).isEmpty();
    }

    @Test
    @Tag("RATE-1")
    void starsMustBeOneToFive() {
        world.theJobIsMarkedCompleted(RESERVATION);

        assertThatThrownBy(() -> world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 0, null)))
                .isInstanceOf(RatingRuleViolation.class);
        assertThatThrownBy(() -> world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 6, null)))
                .isInstanceOf(RatingRuleViolation.class);
        assertThat(world.read.read().ratings()).isEmpty();
        assertThat(world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 3, null)).stars()).isEqualTo(3);
    }

    @Test
    @Tag("RATE-2")
    void homaStaffReadTheRatingsLatestFirstWithTheWordsAndWhenTheyWereGiven() {
        world.theJobIsMarkedCompleted(RESERVATION);
        world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 4, "Easy to reserve"));
        world.clock.advance(Duration.ofMinutes(5));
        world.rate.rate(new RateHomaRequest(PROVIDER, RESERVATION, 5, null));

        var ratings = world.read.read().ratings();

        assertThat(ratings).extracting(rating -> rating.party()).containsExactly("PROVIDER", "CUSTOMER");
        assertThat(ratings.get(0).comment()).isNull();
        assertThat(ratings.get(1).comment()).isEqualTo("Easy to reserve");
        assertThat(ratings.get(1).reservationId()).isEqualTo(RESERVATION);
        assertThat(ratings.get(1).ratedAt()).isEqualTo(FeedbackWorld.SATURDAY_14_00);
    }
}
