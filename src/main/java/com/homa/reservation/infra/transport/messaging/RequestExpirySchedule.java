package com.homa.reservation.infra.transport.messaging;

import com.homa.reservation.usecase.port.in.RequestExpirer;
import org.springframework.scheduling.annotation.Scheduled;

/** Expires the requests no provider answered by their deadline, on a fixed delay (RES-17). */
public class RequestExpirySchedule {

    private final RequestExpirer expirer;

    public RequestExpirySchedule(RequestExpirer expirer) {
        this.expirer = expirer;
    }

    @Scheduled(fixedDelayString = "${homa.reservation.expiry-delay:PT1M}")
    public void run() {
        expirer.expire();
    }
}
