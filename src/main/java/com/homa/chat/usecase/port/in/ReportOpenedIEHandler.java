package com.homa.chat.usecase.port.in;

import com.homa.ie.events.ReportOpenedIE;

/** A report was opened about a reservation: its chat is kept until the report is resolved. */
public interface ReportOpenedIEHandler {

    void handle(ReportOpenedIE event);
}
