package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.CalendarSync;
import com.homa.provider.domain.ProviderId;
import java.util.List;
import java.util.Optional;

public interface CalendarSyncRepository {

    Optional<CalendarSync> findByProviderId(ProviderId providerId);

    /** Every calendar sync that has at least one calendar connected. */
    List<CalendarSync> findAllConnected();

    void save(CalendarSync calendarSync);
}
