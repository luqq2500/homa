package com.homa.payment.infra.transport.messaging;

import com.homa.payment.usecase.port.in.PayoutReleaser;
import org.springframework.scheduling.annotation.Scheduled;

/** Sends the payouts that nothing holds back any more, on a fixed delay (PAID-2). */
public class PayoutReleaseSchedule {

    private final PayoutReleaser releaser;

    public PayoutReleaseSchedule(PayoutReleaser releaser) {
        this.releaser = releaser;
    }

    @Scheduled(fixedDelayString = "${homa.payment.release-delay:PT1M}")
    public void run() {
        releaser.release();
    }
}
