package com.homa.reservation.domain;

import static com.homa.reservation.domain.ReservationFixtures.VALUES;
import static com.homa.reservation.domain.ReservationFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.ProviderSearch.Criteria;
import com.homa.reservation.domain.ProviderSearch.Result;
import com.homa.reservation.domain.ProviderSearch.TimeFilter;
import com.homa.reservation.domain.exception.RuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProviderSearchTest {

    private static final Instant NOW = at(7, 20, 0);
    private static final TimeFilter SATURDAY_4_HOURS_2_HELPERS = new TimeFilter(at(12, 10, 0), Duration.ofHours(4), 2);

    private static ProviderCapacity kemasHome() {
        return ProviderCapacity.of(ReservationFixtures.kemasHome());
    }

    private static ProviderCapacity provider(String id, long rateSen, long travelSen, int activeHelpers) {
        return ProviderCapacity.of(ReservationFixtures.terms(id, AcceptancePolicy.REQUEST, rateSen, travelSen, activeHelpers, 1));
    }

    private static List<String> ids(List<Result> results) {
        return results.stream().map(Result::providerId).toList();
    }

    private static List<String> search(List<ProviderCapacity> providers, Criteria criteria) {
        return ids(ProviderSearch.search(providers, criteria, NOW, VALUES, new Random(1)));
    }

    @Test
    @Tag("SRCH-1")
    void requiresCity() {
        assertThatThrownBy(() -> new Criteria(null, Set.of(), null)).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("SRCH-1"));
        assertThatThrownBy(() -> new Criteria("  ", Set.of(), null)).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> new Criteria("", Set.of(), null)).isInstanceOf(RuleViolation.class);
    }

    @Test
    @Tag("SRCH-1")
    void showsOnlyReservableProvidersCoveringCity() {
        // Aisyah chooses Salak Tinggi and sees Kemas Home. Her sister chooses Shah Alam and doesn't.
        ProviderTerms notReservable = new ProviderTerms("suspended", false, kemasHome().terms().jobs(), kemasHome().terms().tools(),
                kemasHome().terms().cities(), Money.ofSen(2000), Money.ofSen(0), AcceptancePolicy.REQUEST, Duration.ofHours(2), 1,
                Duration.ofHours(1), kemasHome().terms().workingHours(), Duration.ofMinutes(30), 2);
        List<ProviderCapacity> providers = List.of(kemasHome(), ProviderCapacity.of(notReservable));

        assertThat(search(providers, new Criteria("Salak Tinggi", Set.of(), null))).containsExactly("kemas-home");
        assertThat(search(providers, new Criteria("Shah Alam", Set.of(), null))).isEmpty();
    }

    @Test
    @Tag("SRCH-2")
    void showsOnlyProvidersOfferingEveryChosenJob() {
        // Aisyah picks kitchen cleaning and laundry folding: a provider that only does laundry isn't shown.
        ProviderTerms laundryOnly = new ProviderTerms("laundry", true, Set.of("laundry folding"), Set.of(), kemasHome().terms().cities(),
                Money.ofSen(1500), Money.ofSen(0), AcceptancePolicy.REQUEST, Duration.ofHours(2), 1, Duration.ofHours(1),
                kemasHome().terms().workingHours(), Duration.ofMinutes(30), 1);
        List<ProviderCapacity> providers = List.of(kemasHome(), ProviderCapacity.of(laundryOnly));

        assertThat(search(providers, new Criteria("Salak Tinggi", Set.of("kitchen cleaning", "laundry folding"), null))).containsExactly("kemas-home");
        assertThat(search(providers, new Criteria("Salak Tinggi", Set.of("laundry folding"), null))).containsExactlyInAnyOrder("kemas-home", "laundry");
    }

    @Test
    @Tag("SRCH-3")
    void showsOnlyProvidersThatCouldTakeTheReservation() {
        // Aisyah picks Saturday 10:00, 4 hours, 2 helpers. A 3-helper provider with 2 helpers on another job until 11:00 isn't
        // shown; Kemas Home is.
        ProviderCapacity busy = provider("busy", 2500, 2000, 3).claim("other", 2, new TimeInterval(at(12, 8, 0), at(12, 10, 30)));
        Criteria criteria = new Criteria("Salak Tinggi", Set.of(), SATURDAY_4_HOURS_2_HELPERS);

        assertThat(search(List.of(kemasHome(), busy), criteria)).containsExactly("kemas-home");
        assertThat(search(List.of(kemasHome(), busy), new Criteria("Salak Tinggi", Set.of(), null))).containsExactlyInAnyOrder("kemas-home", "busy");
    }

    @Test
    @Tag("SRCH-4")
    void sortsByTotalWhenHoursAndHelpersAreChosen() {
        // For 4 hours and 2 helpers, a provider at RM200 is above Kemas Home at RM220.
        ProviderCapacity cheaper = provider("cheaper", 2500, 0, 2);
        List<Result> results = ProviderSearch.search(List.of(kemasHome(), cheaper), new Criteria("Salak Tinggi", Set.of(), SATURDAY_4_HOURS_2_HELPERS), NOW, VALUES, new Random(1));

        assertThat(ids(results)).containsExactly("cheaper", "kemas-home");
        assertThat(results.get(0).total()).isEqualTo(Money.ofSen(20000));
        assertThat(results.get(1).total()).isEqualTo(Money.ofSen(22000));
        assertThat(results.get(1).hourlyRate()).isEqualTo(Money.ofSen(2500));
        assertThat(results.get(1).travelFee()).isEqualTo(Money.ofSen(2000));
        assertThat(results.get(1).policy()).isEqualTo(AcceptancePolicy.REQUEST);
    }

    @Test
    @Tag("SRCH-4")
    void aLowerRateDoesNotWinWhenItsTravelFeeMakesTheTotalHigher() {
        ProviderCapacity farAway = provider("far", 2000, 9000, 2);

        assertThat(search(List.of(kemasHome(), farAway), new Criteria("Salak Tinggi", Set.of(), SATURDAY_4_HOURS_2_HELPERS))).containsExactly("kemas-home", "far");
    }

    @Test
    @Tag("SRCH-4")
    void sortsByHourlyRateOtherwise() {
        ProviderCapacity cheaper = provider("cheaper", 2000, 5000, 2);
        List<Result> results = ProviderSearch.search(List.of(kemasHome(), cheaper), new Criteria("Salak Tinggi", Set.of(), null), NOW, VALUES, new Random(1));

        assertThat(ids(results)).containsExactly("cheaper", "kemas-home");
        assertThat(results).allSatisfy(r -> assertThat(r.total()).isNull());
    }

    @Test
    @Tag("SRCH-4")
    void shufflesTiesForEachSearch() {
        // Two providers at RM220 swap places between searches.
        List<ProviderCapacity> providers = List.of(provider("a", 2500, 2000, 2), provider("b", 2500, 2000, 2), provider("cheap", 1000, 0, 2));
        Criteria criteria = new Criteria("Salak Tinggi", Set.of(), SATURDAY_4_HOURS_2_HELPERS);

        Set<List<String>> orders = new HashSet<>();
        for (long seed = 0; seed < 20; seed++) {
            List<String> order = ids(ProviderSearch.search(providers, criteria, NOW, VALUES, new Random(seed)));
            assertThat(order.get(0)).as("a cheaper provider is never shuffled below a dearer one").isEqualTo("cheap");
            orders.add(order);
        }
        assertThat(orders).containsExactlyInAnyOrder(List.of("cheap", "a", "b"), List.of("cheap", "b", "a"));
    }
}
