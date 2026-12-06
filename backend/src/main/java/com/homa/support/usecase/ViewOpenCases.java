package com.homa.support.usecase;

import com.homa.support.domain.SupportCase;
import com.homa.support.usecase.dto.OpenCasesRequest;
import com.homa.support.usecase.dto.OpenCasesResponse;
import com.homa.support.usecase.port.in.OpenCasesViewer;
import com.homa.support.usecase.port.out.SupportCaseRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;

public final class ViewOpenCases implements OpenCasesViewer {

    private final SupportCaseRepository cases;
    private final Clock clock;

    public ViewOpenCases(SupportCaseRepository cases, Clock clock) {
        this.cases = cases;
        this.clock = clock;
    }

    /** Oldest first, each with its type, reservation and how long it has been open (SUP-3). */
    @Override
    public OpenCasesResponse view(OpenCasesRequest request) {
        Instant now = clock.instant();
        return new OpenCasesResponse(cases.open().stream()
                .sorted(Comparator.comparing(SupportCase::openedAt))
                .map(c -> new OpenCasesResponse.Case(c.id(), c.type().name(), c.reservationId(), c.openedAt(), Duration.between(c.openedAt(), now).toMinutes()))
                .toList());
    }
}
