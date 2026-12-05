package com.homa.reservation.usecase;

import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.CustomerSchedule;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import java.util.HashMap;
import java.util.Map;

/** Customer schedules kept in memory. Each load is a copy, as it is from a database, so only a save keeps a change. */
final class InMemoryCustomerSchedules implements CustomerScheduleRepository {

    private final Map<CustomerId, CustomerSchedule> stored = new HashMap<>();

    @Override
    public CustomerSchedule load(CustomerId customerId) {
        CustomerSchedule schedule = stored.get(customerId);
        if (schedule == null) {
            return CustomerSchedule.empty(customerId);
        }
        return CustomerSchedule.restore(customerId, schedule.held(), schedule.version());
    }

    @Override
    public void save(CustomerSchedule schedule) {
        stored.put(schedule.customerId(), schedule);
    }
}
