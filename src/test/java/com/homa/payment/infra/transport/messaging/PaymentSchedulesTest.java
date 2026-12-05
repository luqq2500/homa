package com.homa.payment.infra.transport.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PaymentSchedulesTest {

    @Test
    @Tag("PAID-2")
    @Tag("PAID-6")
    void scheduledTriggerCallsItsUsecasePort() {
        AtomicInteger released = new AtomicInteger();
        AtomicInteger retried = new AtomicInteger();

        new PayoutReleaseSchedule(released::incrementAndGet).run();
        new TransferRetrySchedule(retried::incrementAndGet).run();

        assertThat(released).hasValue(1);
        assertThat(retried).hasValue(1);
    }
}
