package com.homa.reservation.usecase.port.out;

import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.CustomerSchedule;

public interface CustomerScheduleRepository {

    /** The stored schedule, or an empty one for a customer that has none yet. */
    CustomerSchedule load(CustomerId customerId);

    /** Fails with a concurrent change when another change was recorded since the schedule was loaded (RES-11). */
    void save(CustomerSchedule schedule);
}
