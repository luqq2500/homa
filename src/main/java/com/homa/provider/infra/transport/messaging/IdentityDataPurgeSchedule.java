package com.homa.provider.infra.transport.messaging;

import com.homa.provider.usecase.port.in.IdentityDataPurger;
import org.springframework.scheduling.annotation.Scheduled;

/** Removes the identity data of the people who left every team twelve months ago, once a day (Compliance). */
public class IdentityDataPurgeSchedule {

    private final IdentityDataPurger purger;

    public IdentityDataPurgeSchedule(IdentityDataPurger purger) {
        this.purger = purger;
    }

    @Scheduled(fixedDelayString = "${homa.provider.purge-delay:PT24H}", initialDelayString = "${homa.provider.purge-delay:PT24H}")
    public void run() {
        purger.purge();
    }
}
