package com.homa.support.usecase.ie;

import com.homa.ie.events.TransferFailedIE;
import com.homa.support.domain.SupportCase;
import com.homa.support.usecase.CaseOpener;
import com.homa.support.usecase.port.in.TransferFailedIEHandler;

public final class HandleTransferFailedIE implements TransferFailedIEHandler {

    private final CaseOpener caseOpener;

    public HandleTransferFailedIE(CaseOpener caseOpener) {
        this.caseOpener = caseOpener;
    }

    @Override
    public void handle(TransferFailedIE event) {
        caseOpener.open(SupportCase.Type.TRANSFER_FAILED, event.reservationId(), event.payoutId());
    }
}
