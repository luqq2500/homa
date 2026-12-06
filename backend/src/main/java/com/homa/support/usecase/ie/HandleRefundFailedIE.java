package com.homa.support.usecase.ie;

import com.homa.ie.events.RefundFailedIE;
import com.homa.support.domain.SupportCase;
import com.homa.support.usecase.CaseOpener;
import com.homa.support.usecase.port.in.RefundFailedIEHandler;

public final class HandleRefundFailedIE implements RefundFailedIEHandler {

    private final CaseOpener caseOpener;

    public HandleRefundFailedIE(CaseOpener caseOpener) {
        this.caseOpener = caseOpener;
    }

    @Override
    public void handle(RefundFailedIE event) {
        caseOpener.open(SupportCase.Type.REFUND_FAILED, event.checkoutId(), event.refundId());
    }
}
