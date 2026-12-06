package com.homa.app;

import com.homa.shared.outbox.OutboxRelay;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Picks up events that were committed but not dispatched, for example because the process stopped in between, and
 * retries events whose listener failed. On AWS Lambda the same call is made from an EventBridge schedule.
 */
class OutboxSweeper {

    private final OutboxRelay relay;

    OutboxSweeper(OutboxRelay relay) {
        this.relay = relay;
    }

    @Scheduled(fixedDelayString = "${homa.outbox.sweep-interval:5s}")
    void sweep() {
        relay.dispatchPending();
    }
}
