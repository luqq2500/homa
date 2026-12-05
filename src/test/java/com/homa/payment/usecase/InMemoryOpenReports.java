package com.homa.payment.usecase;

import com.homa.payment.domain.ReservationId;
import com.homa.payment.usecase.port.out.OpenReports;
import java.util.LinkedHashMap;
import java.util.Map;

final class InMemoryOpenReports implements OpenReports {

    private final Map<String, ReservationId> open = new LinkedHashMap<>();

    @Override
    public boolean opened(String reportId, ReservationId reservation) {
        return open.putIfAbsent(reportId, reservation) == null;
    }

    @Override
    public boolean resolved(String reportId) {
        return open.remove(reportId) != null;
    }

    @Override
    public int countFor(ReservationId reservation) {
        return (int) open.values().stream().filter(reservation::equals).count();
    }
}
