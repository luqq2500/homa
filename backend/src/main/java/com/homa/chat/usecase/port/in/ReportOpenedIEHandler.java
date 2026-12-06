package com.homa.chat.usecase.port.in;

import com.homa.ie.events.ReportOpenedIE;

/** A report is open: the reservation's chat is kept as evidence (Compliance list). */
public interface ReportOpenedIEHandler {

    void handle(ReportOpenedIE event);
}
