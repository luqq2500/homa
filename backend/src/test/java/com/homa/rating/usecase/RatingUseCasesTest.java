package com.homa.rating.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.kernel.Money;
import com.homa.rating.domain.ReservationRatings;
import com.homa.rating.domain.exception.RuleViolation;
import com.homa.rating.usecase.dto.HomaRatingRequest;
import com.homa.rating.usecase.dto.HomaRatingsRequest;
import com.homa.rating.usecase.exception.NotInThisReservation;
import com.homa.rating.usecase.exception.RatingNotAllowed;
import com.homa.rating.usecase.ie.HandleReservationCompletedIE;
import com.homa.rating.usecase.port.out.RatingNotifier;
import com.homa.rating.usecase.port.out.ReservationRatingsRepository;
import java.lang.reflect.RecordComponent;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RatingUseCasesTest {

    private static final Instant NOW = Instant.parse("2026-12-12T08:00:00Z");

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final Map<String, ReservationRatings> stored = new LinkedHashMap<>();
    private final List<String> asked = new ArrayList<>();
    private final ReservationRatingsRepository repository = new ReservationRatingsRepository() {
        @Override
        public void save(ReservationRatings ratings) {
            stored.put(ratings.reservationId(), ratings);
        }

        @Override
        public Optional<ReservationRatings> find(String reservationId) {
            return Optional.ofNullable(stored.get(reservationId));
        }

        @Override
        public List<ReservationRatings> all() {
            return List.copyOf(stored.values());
        }
    };
    private final RatingNotifier notifier = (customerId, providerId, reservationId) -> asked.add(customerId + " and " + providerId + " asked about " + reservationId);

    private void completed() {
        new HandleReservationCompletedIE(repository, notifier).handle(
                new ReservationCompletedIE(UUID.randomUUID(), NOW, "res-1", "aisyah", "kemas-home", Money.ofSen(22000), NOW.plusSeconds(86400), List.of("photo")));
    }

    @Test
    @Tag("RATE-1")
    void asksBothSidesToRateHoma() {
        completed();
        completed();

        assertThat(stored).containsOnlyKeys("res-1");
        assertThat(asked).containsExactly("aisyah and kemas-home asked about res-1");
    }

    @Test
    @Tag("RATE-1")
    void customerAndProviderEachRateCompletedReservation() {
        completed();
        RateHoma rater = new RateHoma(repository, clock);

        assertThat(rater.rate(new HomaRatingRequest("res-1", "CUSTOMER", "aisyah", 4, "Easy to reserve")).rated()).isTrue();
        assertThat(rater.rate(new HomaRatingRequest("res-1", "PROVIDER", "kemas-home", 5, null)).rated()).isTrue();

        assertThat(stored.get("res-1").byCustomer().stars()).isEqualTo(4);
        assertThat(stored.get("res-1").byProvider().stars()).isEqualTo(5);
        assertThat(stored.get("res-1").byCustomer().ratedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> rater.rate(new HomaRatingRequest("res-1", "CUSTOMER", "aisyah", 1, null))).isInstanceOf(RuleViolation.class);
    }

    @Test
    @Tag("RATE-1")
    void aReservationThatIsNotCompletedCannotBeRated() {
        assertThatThrownBy(() -> new RateHoma(repository, clock).rate(new HomaRatingRequest("res-1", "CUSTOMER", "aisyah", 5, null)))
                .isInstanceOf(RatingNotAllowed.class);
    }

    @Test
    @Tag("RATE-1")
    void onlyTheCustomerAndTheProviderOfTheReservationRateIt() {
        completed();
        RateHoma rater = new RateHoma(repository, clock);

        assertThatThrownBy(() -> rater.rate(new HomaRatingRequest("res-1", "CUSTOMER", "mei", 5, null))).isInstanceOf(NotInThisReservation.class);
        assertThatThrownBy(() -> rater.rate(new HomaRatingRequest("res-1", "PROVIDER", "aisyah", 5, null))).isInstanceOf(NotInThisReservation.class);
        assertThat(stored.get("res-1").byCustomer()).isNull();
    }

    @Test
    @Tag("RATE-2")
    void ratingsAreReadableOnlyByHoma() {
        // Kemas Home never sees Aisyah's rating of Homa: the answer to rating says only that it was rated.
        completed();
        RateHoma rater = new RateHoma(repository, clock);
        rater.rate(new HomaRatingRequest("res-1", "CUSTOMER", "aisyah", 4, "Easy to reserve, but I wanted to see the helpers first."));
        rater.rate(new HomaRatingRequest("res-1", "PROVIDER", "kemas-home", 5, null));

        assertThat(Arrays.stream(com.homa.rating.usecase.dto.HomaRatingResponse.class.getRecordComponents()).map(RecordComponent::getName)).containsExactly("rated");
        var all = new ViewHomaRatings(repository).view(new HomaRatingsRequest());

        assertThat(all.ratings()).extracting(r -> r.ratedBy()).containsExactly("CUSTOMER", "PROVIDER");
        assertThat(all.ratings().get(0).stars()).isEqualTo(4);
        assertThat(all.ratings().get(0).comment()).isEqualTo("Easy to reserve, but I wanted to see the helpers first.");
        assertThat(all.ratings().get(0).reservationId()).isEqualTo("res-1");
        assertThat(all.ratings().get(1).stars()).isEqualTo(5);
        assertThat(all.ratings().get(1).ratedAt()).isEqualTo(NOW);
    }

    @Test
    @Tag("RATE-2")
    void aReservationNobodyRatedHasNothingForHomaToRead() {
        completed();

        assertThat(new ViewHomaRatings(repository).view(new HomaRatingsRequest()).ratings()).isEmpty();
    }
}
