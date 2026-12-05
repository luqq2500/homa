package com.homa.support.infra.transport.messaging;

import com.homa.support.usecase.port.in.ReservationDataAnonymiser;
import org.springframework.scheduling.annotation.Scheduled;

/** Removes the words and photos of the resolved reports whose retention is over, once a day (Compliance). */
public class ReservationDataAnonymiserSchedule {

    private final ReservationDataAnonymiser anonymiser;

    public ReservationDataAnonymiserSchedule(ReservationDataAnonymiser anonymiser) {
        this.anonymiser = anonymiser;
    }

    @Scheduled(fixedDelayString = "${homa.support.anonymise-delay:PT24H}", initialDelayString = "${homa.support.anonymise-delay:PT24H}")
    public void run() {
        anonymiser.anonymise();
    }
}
