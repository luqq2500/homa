package com.homa.kernel;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class MalaysiaTimeTest {

    @Test
    void malaysiaIsEightHoursAheadOfUtc() {
        assertThat(MalaysiaTime.ZONE.getRules().getOffset(Instant.parse("2026-12-06T00:00:00Z"))).isEqualTo(ZoneOffset.ofHours(8));
    }

    @Test
    void todayIsTheDateInMalaysiaNotInUtc() {
        // 17:00 UTC on 6 December is already 01:00 on 7 December in Malaysia.
        Clock lateEvening = Clock.fixed(Instant.parse("2026-12-06T17:00:00Z"), ZoneOffset.UTC);
        Clock earlyMorning = Clock.fixed(Instant.parse("2026-12-06T15:59:59Z"), ZoneOffset.UTC);

        assertThat(MalaysiaTime.today(lateEvening)).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(MalaysiaTime.today(earlyMorning)).isEqualTo(LocalDate.of(2026, 12, 6));
    }
}
