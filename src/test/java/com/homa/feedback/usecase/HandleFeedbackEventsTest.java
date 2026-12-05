package com.homa.feedback.usecase;

import static com.homa.feedback.usecase.FeedbackWorld.CUSTOMER;
import static com.homa.feedback.usecase.FeedbackWorld.PROVIDER;
import static com.homa.feedback.usecase.FeedbackWorld.RESERVATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.feedback.domain.ReservationId;
import com.homa.feedback.usecase.dto.RateHomaRequest;
import com.homa.feedback.usecase.exception.ReservationNotFound;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HandleFeedbackEventsTest {

    private final FeedbackWorld world = new FeedbackWorld();

    @Test
    @Tag("RATE-1")
    void aCompletedReservationIsKnownOnceEvenWhenToldTwice() {
        world.theJobIsMarkedCompleted(RESERVATION);
        world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 4, null));

        world.theJobIsMarkedCompleted(RESERVATION);

        assertThat(world.reservations.count()).isEqualTo(1);
        assertThat(world.reservations.find(new ReservationId(RESERVATION)).orElseThrow().ratings()).hasSize(1);
    }

    @Test
    @Tag("RATE-1")
    void erasingACustomerKeepsTheirStarsAndDropsTheirWordsAndTheirAccount() {
        world.theJobIsMarkedCompleted(RESERVATION);
        world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 2, "The helpers were late"));
        world.rate.rate(new RateHomaRequest(PROVIDER, RESERVATION, 5, "Lovely home"));

        world.theCustomersDataIsErased();

        assertThat(world.read.read().ratings())
                .extracting(rating -> rating.party() + ":" + rating.stars() + ":" + rating.comment())
                .containsExactlyInAnyOrder("CUSTOMER:2:null", "PROVIDER:5:Lovely home");
        assertThat(world.reservations.find(new ReservationId(RESERVATION)).orElseThrow().customerAccount()).isEmpty();
    }

    @Test
    @Tag("RATE-1")
    void aCustomerWhoseDataWasErasedCannotRateAfterwards() {
        world.theJobIsMarkedCompleted(RESERVATION);

        world.theCustomersDataIsErased();

        assertThatThrownBy(() -> world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 5, null)))
                .isInstanceOf(ReservationNotFound.class);
        assertThat(world.rate.rate(new RateHomaRequest(PROVIDER, RESERVATION, 5, null)).party()).isEqualTo("PROVIDER");
    }

    @Test
    @Tag("RATE-1")
    void erasingACustomerWithNoCompletedReservationChangesNothing() {
        world.theCustomersDataIsErased();

        assertThat(world.reservations.count()).isZero();
    }
}
