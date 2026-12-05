package com.homa.reservation.infra.transport.messaging;

import com.homa.reservation.usecase.port.in.ReservationDataAnonymiser;
import org.springframework.scheduling.annotation.Scheduled;

/** Clears the personal data of the reservations whose retention is over, once a day (Compliance). */
public class ReservationDataAnonymiserSchedule {

    private final ReservationDataAnonymiser anonymiser;

    public ReservationDataAnonymiserSchedule(ReservationDataAnonymiser anonymiser) {
        this.anonymiser = anonymiser;
    }

    @Scheduled(fixedDelayString = "${homa.reservation.anonymise-delay:PT24H}", initialDelayString = "${homa.reservation.anonymise-delay:PT24H}")
    public void run() {
        anonymiser.anonymise();
    }
}
