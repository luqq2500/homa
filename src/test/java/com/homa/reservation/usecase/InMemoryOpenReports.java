package com.homa.reservation.usecase;

import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.port.out.OpenReports;
import java.util.HashMap;
import java.util.Map;

final class InMemoryOpenReports implements OpenReports {

    private final Map<String, ReservationId> open = new HashMap<>();

    @Override
    public void opened(String reportId, ReservationId reservation) {
        open.put(reportId, reservation);
    }

    @Override
    public void resolved(String reportId) {
        open.remove(reportId);
    }

    @Override
    public boolean anyOpenAbout(ReservationId reservation) {
        return open.containsValue(reservation);
    }
}
