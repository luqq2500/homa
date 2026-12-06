package com.homa.rating.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.rating.domain.ReservationRatings.Side;
import com.homa.rating.domain.exception.RuleViolation;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReservationRatingsTest {

    private static final Instant NOW = Instant.parse("2026-12-12T08:00:00Z");

    private static ReservationRatings completed() {
        return ReservationRatings.forCompleted("res-1", "aisyah", "kemas-home");
    }

    @Test
    @Tag("RATE-1")
    void allowedOnlyAfterReservationIsCompleted() {
        // Ratings exist only for a Completed reservation: nothing is rated until then.
        ReservationRatings ratings = completed();

        assertThat(ratings.reservationId()).isEqualTo("res-1");
        assertThat(ratings.customerId()).isEqualTo("aisyah");
        assertThat(ratings.providerId()).isEqualTo("kemas-home");
        assertThat(ratings.byCustomer()).isNull();
        assertThat(ratings.byProvider()).isNull();
    }

    @Test
    @Tag("RATE-1")
    void oncePerPartyPerReservation() {
        // Aisyah gives Homa 4 stars; Azman gives 5. Neither can rate twice.
        ReservationRatings rated = completed()
                .rate(Side.CUSTOMER, 4, "Easy to reserve, but I wanted to see the helpers first.", NOW)
                .rate(Side.PROVIDER, 5, null, NOW.plusSeconds(60));

        assertThat(rated.byCustomer().stars()).isEqualTo(4);
        assertThat(rated.byCustomer().comment()).isEqualTo("Easy to reserve, but I wanted to see the helpers first.");
        assertThat(rated.byCustomer().ratedAt()).isEqualTo(NOW);
        assertThat(rated.byProvider().stars()).isEqualTo(5);
        assertThat(rated.ratingOf(Side.PROVIDER).ratedAt()).isEqualTo(NOW.plusSeconds(60));
        assertThatThrownBy(() -> rated.rate(Side.CUSTOMER, 1, null, NOW)).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("RATE-1"));
        assertThatThrownBy(() -> rated.rate(Side.PROVIDER, 1, null, NOW)).isInstanceOf(RuleViolation.class);
    }

    @Test
    @Tag("RATE-1")
    void eachSideRatesOnceWhateverTheOtherSideDid() {
        ReservationRatings customerRated = completed().rate(Side.CUSTOMER, 4, null, NOW);
        ReservationRatings providerRated = completed().rate(Side.PROVIDER, 5, null, NOW);

        assertThat(customerRated.ratingOf(Side.CUSTOMER)).isNotNull();
        assertThat(customerRated.ratingOf(Side.PROVIDER)).isNull();
        assertThat(providerRated.ratingOf(Side.PROVIDER)).isNotNull();
        assertThat(providerRated.ratingOf(Side.CUSTOMER)).isNull();
        assertThat(customerRated.rate(Side.PROVIDER, 3, null, NOW).byProvider().stars()).isEqualTo(3);
        assertThat(providerRated.rate(Side.CUSTOMER, 2, null, NOW).byCustomer().stars()).isEqualTo(2);
        assertThatThrownBy(() -> customerRated.rate(Side.CUSTOMER, 1, null, NOW)).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> providerRated.rate(Side.PROVIDER, 1, null, NOW)).isInstanceOf(RuleViolation.class);
    }

    @Test
    @Tag("RATE-1")
    void starsAreOneToFiveWithOptionalComment() {
        for (int stars = 1; stars <= 5; stars++) {
            assertThat(completed().rate(Side.CUSTOMER, stars, null, NOW).byCustomer().stars()).isEqualTo(stars);
        }
        assertThatThrownBy(() -> completed().rate(Side.CUSTOMER, 0, null, NOW)).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> completed().rate(Side.CUSTOMER, 6, null, NOW)).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> completed().rate(Side.PROVIDER, -1, "x", NOW)).isInstanceOf(RuleViolation.class);
        assertThat(completed().rate(Side.CUSTOMER, 3, null, NOW).byCustomer().comment()).isNull();
    }
}
