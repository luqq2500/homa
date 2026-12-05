package com.homa.payment.infra.transport.messaging;

import com.homa.payment.usecase.port.in.TransferRetrier;
import org.springframework.scheduling.annotation.Scheduled;

/** Tries the transfers that failed once more, on a fixed delay, so the retry comes well after the failure (PAID-6). */
public class TransferRetrySchedule {

    private final TransferRetrier retrier;

    public TransferRetrySchedule(TransferRetrier retrier) {
        this.retrier = retrier;
    }

    @Scheduled(fixedDelayString = "${homa.payment.retry-delay:PT15M}")
    public void run() {
        retrier.retry();
    }
}
