package com.homa.provider.infra.transport.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CalendarSyncScheduleTest {

    @Test
    @Tag("OFFER-4")
    void scheduledTriggerCallsItsUsecasePort() {
        AtomicInteger synced = new AtomicInteger();

        new CalendarSyncSchedule(synced::incrementAndGet).run();

        assertThat(synced).hasValue(1);
    }
}
