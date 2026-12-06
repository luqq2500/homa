package com.homa.support.usecase;

import com.homa.support.domain.SupportCase;
import com.homa.support.usecase.port.out.SupportCaseRepository;
import com.homa.support.usecase.port.out.SupportMailer;
import java.time.Clock;
import java.util.UUID;

/** Every Support case opens in the console and is emailed to Support (SUP-2). */
public final class CaseOpener {

    private final SupportCaseRepository cases;
    private final SupportMailer mailer;
    private final Clock clock;

    public CaseOpener(SupportCaseRepository cases, SupportMailer mailer, Clock clock) {
        this.cases = cases;
        this.mailer = mailer;
        this.clock = clock;
    }

    public SupportCase open(SupportCase.Type type, String reservationId, String subjectId) {
        SupportCase opened = SupportCase.open(UUID.randomUUID().toString(), type, reservationId, subjectId, clock.instant());
        cases.save(opened);
        mailer.send(opened);
        return opened;
    }
}
