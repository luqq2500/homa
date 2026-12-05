package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ConnectCalendarRequest;

public interface CalendarConnector {

    void connect(ConnectCalendarRequest request);
}
