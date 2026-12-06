package com.homa.reservation.domain;

import static com.homa.reservation.domain.ReservationFixtures.SATURDAY_10_TO_14;
import static com.homa.reservation.domain.ReservationFixtures.VALUES;
import static com.homa.reservation.domain.ReservationFixtures.at;
import static com.homa.reservation.domain.ReservationFixtures.kemasHome;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.RuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProviderCapacityTest {

    private static final Instant NOW = at(7, 20, 0);

    private static TimeInterval saturday(int fromHour, int fromMinute, int toHour, int toMinute) {
        return new TimeInterval(at(12, fromHour, fromMinute), at(12, toHour, toMinute));
    }

    private static ProviderCapacity kemasHome() {
        return ProviderCapacity.of(ReservationFixtures.kemasHome());
    }

    @Test
    @Tag("CAL-3")
    void holdsHelpersFromJobStartToJobEndPlusBuffer() {
        // Aisyah's 2-helper reservation holds both helpers on Saturday 10:00-14:30, so no one else can reserve then.
        ProviderCapacity capacity = kemasHome().claim("res-1", 2, SATURDAY_10_TO_14);

        assertThat(capacity.holds()).containsExactly(new Hold("res-1", 2, saturday(10, 0, 14, 30)));
        assertThat(capacity.freeHelpers(saturday(14, 0, 15, 0))).isZero();
        assertThat(capacity.freeHelpers(saturday(14, 29, 15, 0))).isZero();
        assertThat(capacity.freeHelpers(saturday(14, 30, 16, 0))).isEqualTo(2);
        assertThat(capacity.freeHelpers(saturday(8, 0, 9, 30))).isEqualTo(2);
        assertThat(capacity.freeHelpers(saturday(8, 0, 10, 0))).as("a job ending at the start still needs its buffer").isZero();
    }

    @Test
    @Tag("CAL-3")
    void allowsOverlappingReservationsWithinActiveHelpers() {
        // If she'd reserved 1 helper, Mei could reserve the other for 11:00-13:00.
        ProviderCapacity capacity = kemasHome().claim("aisyah", 1, SATURDAY_10_TO_14).claim("mei", 1, saturday(11, 0, 13, 0));

        assertThat(capacity.holds()).hasSize(2);
        assertThat(capacity.freeHelpers(saturday(11, 0, 13, 0))).isZero();
    }

    @Test
    @Tag("CAL-3")
    @Tag("RES-5")
    void refusesClaimExceedingActiveHelpersAtAnyMoment() {
        ProviderCapacity capacity = kemasHome().claim("a", 1, saturday(10, 0, 12, 0)).claim("b", 1, saturday(13, 0, 15, 0));

        // 2 helpers over 11:00-14:00 meet a held helper at 11:00 and another from 13:00 (including the buffer after job a).
        assertThatThrownBy(() -> capacity.claim("c", 2, saturday(11, 0, 14, 0)))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("CAL-3"));
        // 1 helper over 12:30-13:00 is free at the start, but job b takes the second helper... only one is held then.
        assertThat(capacity.claim("d", 1, saturday(12, 30, 13, 0)).holds()).hasSize(3);
        // A hold that begins in the middle of the job time still counts.
        ProviderCapacity later = kemasHome().claim("late", 2, saturday(12, 0, 13, 0));
        assertThat(later.freeHelpers(saturday(10, 0, 12, 0))).as("the buffer of 10:00-12:00 runs into the hold at 12:00").isZero();
        assertThat(later.freeHelpers(saturday(9, 0, 11, 0))).isEqualTo(2);
    }

    @Test
    @Tag("RES-5")
    void offersOnlyHelpersFreeForWholeJobTime() {
        // One helper is on a job elsewhere until 10:00, plus a 30-minute buffer: at 10:00 Aisyah can choose 1 helper, not 2;
        // from 10:30 she can choose 2.
        ProviderCapacity capacity = kemasHome().claim("elsewhere", 1, saturday(8, 0, 10, 0));
        TimeInterval at10 = saturday(10, 0, 12, 0);
        TimeInterval at1030 = saturday(10, 30, 12, 30);

        assertThat(capacity.freeHelpers(at10)).isEqualTo(1);
        assertThat(capacity.canTake(at10, 1, NOW, VALUES)).isTrue();
        assertThat(capacity.canTake(at10, 2, NOW, VALUES)).isFalse();
        assertThat(capacity.freeHelpers(at1030)).isEqualTo(2);
        assertThat(capacity.canTake(at1030, 2, NOW, VALUES)).isTrue();
        assertThat(capacity.refusal(at10, 2, NOW, VALUES)).hasValueSatisfying(r -> assertThat(r.rule()).isEqualTo("RES-5"));
    }

    @Test
    @Tag("CAL-3")
    void declineExpiryOrCancellationFreesHelpers() {
        ProviderCapacity held = kemasHome().claim("res-1", 2, SATURDAY_10_TO_14).claim("res-2", 0, saturday(8, 0, 9, 0));

        ProviderCapacity freed = held.release("res-1");

        assertThat(freed.holds()).extracting(Hold::reservationId).containsExactly("res-2");
        assertThat(freed.freeHelpers(SATURDAY_10_TO_14)).isEqualTo(2);
        assertThat(freed.release("unknown")).isEqualTo(freed);
    }

    @Test
    @Tag("RES-10")
    void claimsCountInOrderConfirmationsAreRecorded() {
        // Aisyah and Mei both pay for 2 helpers on Saturday 10:00: Aisyah's confirms at 20:01 and Mei's at 20:02.
        ProviderCapacity afterAisyah = kemasHome().claim("aisyah", 2, SATURDAY_10_TO_14);

        assertThatThrownBy(() -> afterAisyah.claim("mei", 2, SATURDAY_10_TO_14)).isInstanceOf(RuleViolation.class);
        assertThat(afterAisyah.holds()).extracting(Hold::reservationId).containsExactly("aisyah");
    }

    @Test
    @Tag("PRV-16")
    void holdsAlreadyMadeSurviveDeactivation() {
        // Two overlapping 1-helper jobs on Saturday morning. Azman deactivates Nurul on Wednesday: both jobs stay as they are,
        // and from then on customers can reserve only 1 helper at a time.
        ProviderCapacity capacity = kemasHome().claim("a", 1, saturday(9, 0, 11, 0)).claim("b", 1, saturday(10, 0, 12, 0));
        ProviderTerms oneHelper = new ProviderTerms("kemas-home", true, kemasHome().terms().jobs(), kemasHome().terms().tools(),
                kemasHome().terms().cities(), kemasHome().terms().hourlyRate(), kemasHome().terms().travelFee(), AcceptancePolicy.REQUEST,
                Duration.ofHours(2), 1, Duration.ofHours(1), kemasHome().terms().workingHours(), Duration.ofMinutes(30), 1);

        ProviderCapacity afterDeactivation = capacity.withTerms(oneHelper);

        assertThat(afterDeactivation.holds()).isEqualTo(capacity.holds());
        assertThat(afterDeactivation.freeHelpers(saturday(9, 0, 12, 0))).isZero();
        assertThat(afterDeactivation.freeHelpers(saturday(14, 0, 16, 0))).isEqualTo(1);
        assertThat(afterDeactivation.canTake(saturday(14, 0, 16, 0), 2, NOW, VALUES)).isFalse();
        assertThat(afterDeactivation.canTake(saturday(14, 0, 16, 0), 1, NOW, VALUES)).isTrue();
    }

    @Test
    @Tag("CAL-1")
    void syncedEventsReplaceEachOtherAndKeepTheHolds() {
        ProviderCapacity capacity = kemasHome().claim("a", 1, SATURDAY_10_TO_14).withBusyBlocks(List.of(saturday(15, 0, 16, 0)));

        ProviderCapacity resynced = capacity.withBusyBlocks(List.of());

        assertThat(capacity.busyBlocks()).hasSize(1);
        assertThat(resynced.busyBlocks()).isEmpty();
        assertThat(resynced.holds()).hasSize(1);
        assertThat(resynced.terms()).isEqualTo(capacity.terms());
    }

    @Test
    @Tag("RES-2")
    void offersOnlyStartTimesCheckoutWouldAccept() {
        // A 4-hour, 2-helper reservation on Saturday: starts from 8:00 to 14:00 in 15-minute steps (25 of them).
        ProviderCapacity capacity = kemasHome();
        LocalDate saturday = LocalDate.of(2026, 12, 12);

        List<Instant> starts = capacity.availableStarts(saturday, Duration.ofHours(4), 2, NOW, VALUES);

        assertThat(starts).hasSize(25).startsWith(at(12, 8, 0)).endsWith(at(12, 14, 0));
        assertThat(starts.get(1)).isEqualTo(at(12, 8, 15));

        // A synced appointment 13:00-14:00 leaves only the starts whose 4 hours end by 13:00, and the one at 14:00.
        ProviderCapacity busy = capacity.withBusyBlocks(List.of(saturday(13, 0, 14, 0)));
        assertThat(busy.availableStarts(saturday, Duration.ofHours(4), 2, NOW, VALUES))
                .containsExactly(at(12, 8, 0), at(12, 8, 15), at(12, 8, 30), at(12, 8, 45), at(12, 9, 0), at(12, 14, 0));
    }

    @Test
    @Tag("RES-2")
    void aDayWithoutWorkingHoursOffersNoStart() {
        assertThat(kemasHome().availableStarts(LocalDate.of(2026, 12, 13), Duration.ofHours(1), 1, NOW, VALUES)).isEmpty();
    }

    @Test
    @Tag("RES-3")
    void startsTooSoonAreNotOffered() {
        // At Saturday 7:00 the earliest start is 9:00.
        List<Instant> starts = kemasHome().availableStarts(LocalDate.of(2026, 12, 12), Duration.ofHours(1), 1, at(12, 7, 0), VALUES);

        assertThat(starts).startsWith(at(12, 9, 0)).doesNotContain(at(12, 8, 45));
    }
}
