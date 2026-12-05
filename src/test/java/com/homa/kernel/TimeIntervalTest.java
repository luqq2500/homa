package com.homa.kernel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Times are Saturday 12 December 2026 in Malaysia (UTC+8), the example setup's Saturday. */
class TimeIntervalTest {

    private static Instant saturday(int hour, int minute) {
        return LocalDateTime.of(2026, 12, 12, hour, minute).toInstant(ZoneOffset.ofHours(8));
    }

    private static TimeInterval saturday(int fromHour, int fromMinute, int toHour, int toMinute) {
        return new TimeInterval(saturday(fromHour, fromMinute), saturday(toHour, toMinute));
    }

    private final TimeInterval jobTime = saturday(10, 0, 14, 0);

    @Test
    void anIntervalLastsFromItsStartToItsEnd() {
        assertThat(jobTime.duration()).isEqualTo(Duration.ofHours(4));
    }

    @Test
    void anIntervalIsEqualToAnotherWithTheSameStartAndEnd() {
        assertThat(saturday(10, 0, 14, 0)).isEqualTo(jobTime).hasSameHashCodeAs(jobTime);
        assertThat(saturday(10, 0, 14, 1)).isNotEqualTo(jobTime);
    }

    @Test
    void anIntervalMustEndAfterItStarts() {
        assertThatThrownBy(() -> saturday(10, 0, 10, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> saturday(10, 0, 9, 59)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anIntervalNeedsAStartAndAnEnd() {
        assertThatThrownBy(() -> new TimeInterval(null, saturday(10, 0)))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("start");
        assertThatThrownBy(() -> new TimeInterval(saturday(10, 0), null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("end");
    }

    @Test
    @Tag("RES-10")
    @Tag("RES-11")
    void intervalsThatIntersectOverlap() {
        assertThat(jobTime.overlaps(saturday(12, 0, 16, 0))).isTrue();
        assertThat(jobTime.overlaps(saturday(8, 0, 10, 1))).isTrue();
        assertThat(jobTime.overlaps(saturday(11, 0, 12, 0))).isTrue();
        assertThat(jobTime.overlaps(saturday(9, 0, 15, 0))).isTrue();
        assertThat(jobTime.overlaps(jobTime)).isTrue();
    }

    @Test
    void overlappingDoesNotDependOnWhichIntervalIsAsked() {
        TimeInterval later = saturday(12, 0, 16, 0);

        assertThat(later.overlaps(jobTime)).isTrue();
        assertThat(saturday(8, 0, 10, 1).overlaps(jobTime)).isTrue();
    }

    @Test
    @Tag("RES-10")
    void touchingIntervalsDoNotOverlap() {
        assertThat(jobTime.overlaps(saturday(14, 0, 16, 0))).isFalse();
        assertThat(jobTime.overlaps(saturday(8, 0, 10, 0))).isFalse();
        assertThat(saturday(14, 0, 16, 0).overlaps(jobTime)).isFalse();
        assertThat(saturday(8, 0, 10, 0).overlaps(jobTime)).isFalse();
    }

    @Test
    void intervalsApartDoNotOverlap() {
        assertThat(jobTime.overlaps(saturday(15, 0, 16, 0))).isFalse();
        assertThat(jobTime.overlaps(saturday(7, 0, 9, 0))).isFalse();
    }

    @Test
    void anIntervalEnclosesItselfAndAnythingInsideIt() {
        TimeInterval workingHours = saturday(8, 0, 18, 0);

        assertThat(workingHours.encloses(jobTime)).isTrue();
        assertThat(workingHours.encloses(workingHours)).isTrue();
        assertThat(workingHours.encloses(saturday(8, 0, 9, 0))).isTrue();
        assertThat(workingHours.encloses(saturday(17, 0, 18, 0))).isTrue();
    }

    @Test
    void anIntervalDoesNotEncloseAnythingStartingEarlierOrEndingLater() {
        TimeInterval workingHours = saturday(8, 0, 18, 0);

        assertThat(workingHours.encloses(saturday(7, 59, 12, 0))).isFalse();
        assertThat(workingHours.encloses(saturday(12, 0, 18, 1))).isFalse();
        assertThat(workingHours.encloses(saturday(6, 0, 20, 0))).isFalse();
        assertThat(jobTime.encloses(workingHours)).isFalse();
    }

    @Test
    void anIntervalCanEndLaterByAnExtraDuration() {
        TimeInterval withBuffer = jobTime.endingLaterBy(Duration.ofMinutes(30));
        TimeInterval protectionWindow = jobTime.endingLaterBy(Duration.ofHours(24));

        assertThat(withBuffer).isEqualTo(saturday(10, 0, 14, 30));
        assertThat(protectionWindow.start()).isEqualTo(saturday(10, 0));
        assertThat(protectionWindow.end()).isEqualTo(saturday(14, 0).plus(Duration.ofHours(24)));
    }

    @Test
    void endingLaterByTooLittleToStayAnIntervalIsRefused() {
        assertThatThrownBy(() -> jobTime.endingLaterBy(Duration.ofHours(-4)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
