package com.homa.reservation.domain;

import com.homa.kernel.MalaysiaTime;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.RuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * What a provider can take: its terms, its synced busy time and the helpers its reservations hold. A reservation fits
 * when it is inside working hours and outside synced events (RES-2), has enough notice (RES-3), a valid duration (RES-4),
 * enough helpers that are free for its whole time (RES-5, CAL-3) and starts within the booking horizon (RES-28).
 */
public record ProviderCapacity(ProviderTerms terms, List<TimeInterval> busyBlocks, List<Hold> holds) {

    public ProviderCapacity {
        busyBlocks = List.copyOf(busyBlocks);
        holds = List.copyOf(holds);
    }

    public static ProviderCapacity of(ProviderTerms terms) {
        return new ProviderCapacity(terms, List.of(), List.of());
    }

    public ProviderCapacity withTerms(ProviderTerms newTerms) {
        return new ProviderCapacity(newTerms, busyBlocks, holds);
    }

    public ProviderCapacity withBusyBlocks(List<TimeInterval> blocks) {
        return new ProviderCapacity(terms, blocks, holds);
    }

    /** The first rule a reservation of this job time and number of helpers would break, if any. */
    public Optional<Refusal> refusal(TimeInterval job, int helpers, Instant now, HomaValues values) {
        return Stream.<Supplier<Optional<Refusal>>>of(
                        () -> workingHoursRefusal(job),
                        () -> syncedEventsRefusal(job),
                        () -> noticeRefusal(job, now),
                        () -> horizonRefusal(job, now, values),
                        () -> durationRefusal(job, values),
                        () -> helpersRefusal(job, helpers))
                .map(Supplier::get)
                .flatMap(Optional::stream)
                .findFirst();
    }

    private Optional<Refusal> workingHoursRefusal(TimeInterval job) {
        return withinWorkingHours(job) ? Optional.empty() : Optional.of(new Refusal("RES-2", "The job time is outside the provider's working hours"));
    }

    private Optional<Refusal> syncedEventsRefusal(TimeInterval job) {
        return busyBlocks.stream().anyMatch(job::overlaps) ? Optional.of(new Refusal("RES-2", "The job time overlaps the provider's synced events")) : Optional.empty();
    }

    private Optional<Refusal> noticeRefusal(TimeInterval job, Instant now) {
        return job.start().isBefore(now.plus(terms.minimumNotice()))
                ? Optional.of(new Refusal("RES-3", "The notice is shorter than the provider's minimum of " + terms.minimumNotice()))
                : Optional.empty();
    }

    private Optional<Refusal> horizonRefusal(TimeInterval job, Instant now, HomaValues values) {
        return job.start().isAfter(now.plus(values.bookingHorizon()))
                ? Optional.of(new Refusal("RES-28", "A job starts at most " + values.bookingHorizon().toDays() + " days after the reservation is made"))
                : Optional.empty();
    }

    private Optional<Refusal> durationRefusal(TimeInterval job, HomaValues values) {
        Duration duration = Duration.between(job.start(), job.end());
        boolean valid = duration.compareTo(terms.minimumDuration()) >= 0 && duration.toMillis() % values.durationStep().toMillis() == 0;
        return valid ? Optional.empty() : Optional.of(new Refusal("RES-4", "A reservation lasts at least " + terms.minimumDuration() + ", in steps of " + values.durationStep()));
    }

    private Optional<Refusal> helpersRefusal(TimeInterval job, int helpers) {
        if (helpers < terms.minimumHelpers()) {
            return Optional.of(new Refusal("RES-5", "A reservation needs at least " + terms.minimumHelpers() + " helpers"));
        }
        int free = freeHelpers(job);
        return helpers > free ? Optional.of(new Refusal("RES-5", "Only " + free + " helpers are free for the whole job time")) : Optional.empty();
    }

    public boolean canTake(TimeInterval job, int helpers, Instant now, HomaValues values) {
        return refusal(job, helpers, now, values).isEmpty();
    }

    /**
     * The start times on a day, in 15-minute steps within working hours, at which a reservation of this length and number
     * of helpers would be accepted (RES-2 to RES-5, RES-28): only valid choices are offered (§4.4).
     */
    public List<Instant> availableStarts(LocalDate date, Duration duration, int helpers, Instant now, HomaValues values) {
        DailyHours day = terms.workingHours().getOrDefault(date.getDayOfWeek(), DailyHours.NONE);
        List<Instant> starts = new ArrayList<>();
        Duration window = Duration.between(day.start(), day.end());
        for (Duration offset = Duration.ZERO; offset.plus(duration).compareTo(window) <= 0; offset = offset.plus(values.durationStep())) {
            Instant begin = date.atTime(day.start()).plus(offset).atZone(MalaysiaTime.ZONE).toInstant();
            if (canTake(new TimeInterval(begin, begin.plus(duration)), helpers, now, values)) {
                starts.add(begin);
            }
        }
        return starts;
    }

    /** The helpers free at every moment of the job time and the buffer after it: active helpers less the most held at once. */
    public int freeHelpers(TimeInterval job) {
        TimeInterval held = heldTime(job);
        List<Instant> moments = new ArrayList<>();
        moments.add(held.start());
        holds.stream().map(h -> h.interval().start()).filter(held::contains).forEach(moments::add);
        int mostHeld = moments.stream().mapToInt(this::heldAt).max().orElse(0);
        return Math.max(0, terms.activeHelpers() - mostHeld);
    }

    /** Takes the helpers for a reservation, if they are free for its whole time (CAL-3). */
    public ProviderCapacity claim(String reservationId, int helpers, TimeInterval job) {
        if (helpers > freeHelpers(job)) {
            throw new RuleViolation("CAL-3", "Only " + freeHelpers(job) + " helpers are free for the whole job time");
        }
        List<Hold> next = new ArrayList<>(holds);
        next.add(new Hold(reservationId, helpers, heldTime(job)));
        return new ProviderCapacity(terms, busyBlocks, next);
    }

    /** A decline, expiry, withdrawal or cancellation frees the helpers (CAL-3). */
    public ProviderCapacity release(String reservationId) {
        return new ProviderCapacity(terms, busyBlocks, holds.stream().filter(h -> !h.reservationId().equals(reservationId)).toList());
    }

    private TimeInterval heldTime(TimeInterval job) {
        return new TimeInterval(job.start(), job.end().plus(terms.buffer()));
    }

    private int heldAt(Instant moment) {
        return holds.stream().filter(h -> h.interval().contains(moment)).mapToInt(Hold::helpers).sum();
    }

    private boolean withinWorkingHours(TimeInterval job) {
        ZonedDateTime start = job.start().atZone(MalaysiaTime.ZONE);
        ZonedDateTime end = job.end().atZone(MalaysiaTime.ZONE);
        DailyHours day = terms.workingHours().get(start.getDayOfWeek());
        return day != null
                && start.toLocalDate().equals(end.toLocalDate())
                && !start.toLocalTime().isBefore(day.start())
                && !end.toLocalTime().isAfter(day.end());
    }
}
