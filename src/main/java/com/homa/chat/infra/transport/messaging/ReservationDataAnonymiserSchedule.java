package com.homa.chat.infra.transport.messaging;

import com.homa.chat.usecase.port.in.ReservationDataAnonymiser;
import org.springframework.scheduling.annotation.Scheduled;

/** Clears the messages of the reservation chats whose retention is over, once a day (Compliance). */
public class ReservationDataAnonymiserSchedule {

    private final ReservationDataAnonymiser anonymiser;

    public ReservationDataAnonymiserSchedule(ReservationDataAnonymiser anonymiser) {
        this.anonymiser = anonymiser;
    }

    @Scheduled(fixedDelayString = "${homa.chat.anonymise-delay:PT24H}", initialDelayString = "${homa.chat.anonymise-delay:PT24H}")
    public void run() {
        anonymiser.anonymise();
    }
}
