package com.homa.reservation.infra.transport.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReservationSchedulesTest {

    @Test
    @Tag("RES-17")
    void scheduledTriggerCallsItsUsecasePort() {
        AtomicInteger expired = new AtomicInteger();
        AtomicInteger reminded = new AtomicInteger();

        new RequestExpirySchedule(expired::incrementAndGet).run();
        new CompletionReminderSchedule(reminded::incrementAndGet).run();

        assertThat(expired).hasValue(1);
        assertThat(reminded).hasValue(1);
    }
}
