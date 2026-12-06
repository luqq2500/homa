package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.CalendarSettingRequest;
import com.homa.provider.usecase.dto.CalendarSettingResponse;

/** The provider sets its working days and hours, its buffer and the external calendar to sync (CAL-1, CAL-2). A buffer left out keeps the current one. */
public interface CalendarSetter {

    CalendarSettingResponse set(CalendarSettingRequest request);
}
