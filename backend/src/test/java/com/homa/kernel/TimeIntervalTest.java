package com.homa.kernel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TimeIntervalTest {

    private static final ZoneId KUALA_LUMPUR = ZoneId.of("Asia/Kuala_Lumpur");

    /** A time written the way the Features page writes it, in Malaysian time. */
    private static Instant at(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(KUALA_LUMPUR).toInstant();
    }

    private static TimeInterval between(String start, String end) {
        return new TimeInterval(at(start), at(end));
    }

    @Test
    @Tag("Until")
    void timeIntervalExcludesItsEnd() {
        // Free cancellation until Friday 10:00 has ended at 10:00 exactly.
        TimeInterval freeCancellation = between("2026-12-09T10:00", "2026-12-11T10:00");

        assertThat(freeCancellation.contains(at("2026-12-11T09:59:59"))).isTrue();
        assertThat(freeCancellation.contains(at("2026-12-11T10:00"))).isFalse();
        assertThat(freeCancellation.contains(at("2026-12-11T10:00:01"))).isFalse();
    }

    @Test
    @Tag("Until")
    void timeIntervalIncludesItsStart() {
        TimeInterval jobTime = between("2026-12-12T10:00", "2026-12-12T14:00");

        assertThat(jobTime.contains(at("2026-12-12T10:00"))).isTrue();
        assertThat(jobTime.contains(at("2026-12-12T09:59:59"))).isFalse();
    }

    @Test
    @Tag("Until")
    @Tag("CAL-3")
    void timeIntervalsTouchingAtOneInstantDoNotOverlap() {
        // Mei's reservation ends at 14:00 as Aisyah's job time starts.
        TimeInterval first = between("2026-12-12T10:00", "2026-12-12T14:00");
        TimeInterval second = between("2026-12-12T14:00", "2026-12-12T18:00");

        assertThat(first.overlaps(second)).isFalse();
        assertThat(second.overlaps(first)).isFalse();
    }

    @Test
    @Tag("CAL-3")
    void timeIntervalsSharingAnyTimeOverlap() {
        TimeInterval heldWithBuffer = between("2026-12-12T10:00", "2026-12-12T14:30");
        TimeInterval later = between("2026-12-12T14:00", "2026-12-12T18:00");
        TimeInterval inside = between("2026-12-12T11:00", "2026-12-12T13:00");

        assertThat(heldWithBuffer.overlaps(later)).isTrue();
        assertThat(later.overlaps(heldWithBuffer)).isTrue();
        assertThat(heldWithBuffer.overlaps(inside)).isTrue();
        assertThat(inside.overlaps(heldWithBuffer)).isTrue();
    }

    @Test
    @Tag("CAL-3")
    void timeIntervalsSeparatedByAGapDoNotOverlap() {
        TimeInterval morning = between("2026-12-12T08:00", "2026-12-12T10:00");
        TimeInterval afternoon = between("2026-12-12T14:00", "2026-12-12T16:00");

        assertThat(morning.overlaps(afternoon)).isFalse();
        assertThat(afternoon.overlaps(morning)).isFalse();
    }

    @Test
    void timeIntervalMustEndAfterItStarts() {
        assertThatThrownBy(() -> between("2026-12-12T10:00", "2026-12-12T10:00"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> between("2026-12-12T14:00", "2026-12-12T10:00"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
