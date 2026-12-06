package com.homa.support.usecase;

import com.homa.support.domain.SupportCase;
import com.homa.support.usecase.dto.CaseCloseRequest;
import com.homa.support.usecase.dto.CaseCloseResponse;
import com.homa.support.usecase.exception.CaseNotFound;
import com.homa.support.usecase.port.in.CaseCloser;
import com.homa.support.usecase.port.out.SupportCaseRepository;
import com.homa.support.usecase.port.out.SupportNotifier;
import java.time.Clock;

public final class CloseCase implements CaseCloser {

    private final SupportCaseRepository cases;
    private final SupportNotifier notifier;
    private final Clock clock;

    public CloseCase(SupportCaseRepository cases, SupportNotifier notifier, Clock clock) {
        this.cases = cases;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public CaseCloseResponse close(CaseCloseRequest request) {
        SupportCase closed = cases.find(request.caseId()).orElseThrow(() -> new CaseNotFound("No case " + request.caseId())).close(request.note(), clock.instant());
        cases.save(closed);
        notifier.bothToldCaseClosed(closed);
        return new CaseCloseResponse(closed.id());
    }
}
