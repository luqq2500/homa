package com.homa.reservation.domain;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.RuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Search Providers (F5): by city, jobs and time, cheapest first. */
public final class ProviderSearch {

    private ProviderSearch() {}

    /** The time a customer picked: a start, the hours and the helpers (SRCH-3). */
    public record TimeFilter(Instant start, Duration duration, int helpers) {}

    /** A city is required (SRCH-1); jobs and time are optional filters (SRCH-2, SRCH-3). */
    public record Criteria(String city, Set<String> jobs, TimeFilter time) {

        public Criteria {
            if (city == null || city.isBlank()) {
                throw new RuleViolation("SRCH-1", "A customer must choose a city to search");
            }
            jobs = Set.copyOf(jobs);
        }
    }

    /** What a result shows: the rate, the travel fee and, once hours and helpers are chosen, the total. */
    public record Result(String providerId, Money hourlyRate, Money travelFee, Money total, AcceptancePolicy policy) {}

    private static boolean shown(ProviderCapacity capacity, Criteria criteria, Instant now, HomaValues values) {
        return matchesCityAndJobs(capacity.terms(), criteria) && couldTakeTheTime(capacity, criteria.time(), now, values);
    }

    private static boolean matchesCityAndJobs(ProviderTerms terms, Criteria criteria) {
        return terms.reservable() && terms.covers(criteria.city()) && terms.offersAll(criteria.jobs());
    }

    private static boolean couldTakeTheTime(ProviderCapacity capacity, TimeFilter time, Instant now, HomaValues values) {
        return time == null || capacity.canTake(new TimeInterval(time.start(), time.start().plus(time.duration())), time.helpers(), now, values);
    }

    /**
     * Only providers that cover the city and can be reserved (SRCH-1), offer every chosen job (SRCH-2) and could take the
     * chosen time (SRCH-3) are shown, cheapest first (SRCH-4): by total when hours and helpers are chosen, otherwise by
     * hourly rate. Providers that tie are shuffled for each search (SRCH-4).
     */
    public static List<Result> search(Collection<ProviderCapacity> providers, Criteria criteria, Instant now, HomaValues values, Random random) {
        List<Result> found = new ArrayList<>();
        for (ProviderCapacity capacity : providers) {
            if (shown(capacity, criteria, now, values)) {
                ProviderTerms terms = capacity.terms();
                Money total = criteria.time() == null ? null : terms.totalFor(criteria.time().duration(), criteria.time().helpers());
                found.add(new Result(terms.providerId(), terms.hourlyRate(), terms.travelFee(), total, terms.policy()));
            }
        }
        Collections.shuffle(found, random);
        found.sort(Comparator.comparingLong(r -> (r.total() != null ? r.total() : r.hourlyRate()).sen()));
        return found;
    }
}
