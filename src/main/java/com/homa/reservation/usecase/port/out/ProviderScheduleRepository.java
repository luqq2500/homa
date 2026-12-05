package com.homa.reservation.usecase.port.out;

import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderSchedule;

public interface ProviderScheduleRepository {

    /** The stored schedule, or an empty one for a provider that has none yet. */
    ProviderSchedule load(ProviderId providerId);

    /** Fails with a concurrent change when another change was recorded since the schedule was loaded (RES-12). */
    void save(ProviderSchedule schedule);
}
