package com.homa.reservation.usecase;

import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderSchedule;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import java.util.HashMap;
import java.util.Map;

/** Provider schedules kept in memory. Each load is a copy, as it is from a database, so only a save keeps a change. */
final class InMemoryProviderSchedules implements ProviderScheduleRepository {

    private final Map<ProviderId, ProviderSchedule> stored = new HashMap<>();

    @Override
    public ProviderSchedule load(ProviderId providerId) {
        ProviderSchedule schedule = stored.get(providerId);
        if (schedule == null) {
            return ProviderSchedule.empty(providerId);
        }
        return ProviderSchedule.restore(
                providerId,
                schedule.workingHours(),
                schedule.workingHoursAsOf(),
                schedule.busy(),
                schedule.busyAsOf(),
                schedule.held(),
                schedule.version());
    }

    @Override
    public void save(ProviderSchedule schedule) {
        stored.put(schedule.providerId(), schedule);
    }
}
