package com.homa.chat.usecase.port.out;

/** The reports that are open about each reservation, as Support announced them. A reservation's chat in one is kept. */
public interface OpenReports {

    void opened(String reportId, String reservationId);

    void resolved(String reportId);

    boolean anyOpenAbout(String reservationId);
}
