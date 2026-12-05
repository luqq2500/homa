package com.homa.chat.usecase;

import com.homa.chat.usecase.port.out.OpenReports;
import java.util.HashMap;
import java.util.Map;

final class InMemoryOpenReports implements OpenReports {

    private final Map<String, String> open = new HashMap<>();

    @Override
    public void opened(String reportId, String reservationId) {
        open.put(reportId, reservationId);
    }

    @Override
    public void resolved(String reportId) {
        open.remove(reportId);
    }

    @Override
    public boolean anyOpenAbout(String reservationId) {
        return open.containsValue(reservationId);
    }
}
