package com.homa.kernel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TimeIntervalTest {

    private static final ZoneId KUALA_LUMPUR = ZoneId.of("Asia/Kuala_Lumpur");

    /** December 2026: Monday 7 is the request day, Friday 11 and Saturday 12 follow. */
    private static Instant at(int dayOfDecember, int hour, int minute) {
        return ZonedDateTime.of(2026, 12, dayOfDecember, hour, minute, 0, 0, KUALA_LUMPUR).toInstant();
    }

    private static TimeInterval between(Instant start, Instant end) {
        return new TimeInterval(start, end);
    }

    @Test
    @Tag("Until")
    void timeIntervalExcludesItsEnd() {
        // Free cancellation until Friday 10:00 has ended at 10:00 exactly.
        TimeInterval freeCancellation = between(at(7, 20, 0), at(11, 10, 0));

        assertThat(freeCancellation.contains(at(11, 9, 59))).isTrue();
        assertThat(freeCancellation.contains(at(11, 10, 0))).isFalse();
    }

    @Test
    @Tag("Until")
    void timeIntervalIncludesItsStart() {
        TimeInterval jobTime = between(at(12, 10, 0), at(12, 14, 0));

        assertThat(jobTime.contains(at(12, 10, 0))).isTrue();
        assertThat(jobTime.contains(at(12, 9, 59))).isFalse();
    }

    @Test
    @Tag("Until")
    @Tag("CAL-3")
    void timeIntervalsTouchingAtOneInstantDoNotOverlap() {
        TimeInterval jobTime = between(at(12, 10, 0), at(12, 14, 0));
        TimeInterval nextJob = between(at(12, 14, 0), at(12, 16, 0));

        assertThat(jobTime.overlaps(nextJob)).isFalse();
        assertThat(nextJob.overlaps(jobTime)).isFalse();
    }

    @Test
    @Tag("CAL-3")
    void timeIntervalsSharingAnyTimeOverlap() {
        TimeInterval aisyahsJob = between(at(12, 10, 0), at(12, 14, 30));
        TimeInterval meisJob = between(at(12, 11, 0), at(12, 13, 0));
        TimeInterval laterJob = between(at(12, 14, 0), at(12, 16, 0));

        assertThat(aisyahsJob.overlaps(meisJob)).isTrue();
        assertThat(meisJob.overlaps(aisyahsJob)).isTrue();
        assertThat(aisyahsJob.overlaps(laterJob)).isTrue();
        assertThat(laterJob.overlaps(aisyahsJob)).isTrue();
        assertThat(aisyahsJob.overlaps(aisyahsJob)).isTrue();
    }

    @Test
    @Tag("CAL-3")
    void timeIntervalsApartDoNotOverlap() {
        TimeInterval morning = between(at(12, 8, 0), at(12, 10, 0));
        TimeInterval afternoon = between(at(12, 13, 0), at(12, 14, 0));

        assertThat(morning.overlaps(afternoon)).isFalse();
        assertThat(afternoon.overlaps(morning)).isFalse();
    }

    @Test
    void timeIntervalMustStartBeforeItEnds() {
        assertThatThrownBy(() -> between(at(12, 14, 0), at(12, 10, 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> between(at(12, 10, 0), at(12, 10, 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
