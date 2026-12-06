package com.homa.support.usecase.ie;

import com.homa.ie.events.CustomerDataRequestedIE;
import com.homa.support.domain.SupportCase;
import com.homa.support.usecase.CaseOpener;
import com.homa.support.usecase.port.in.CustomerDataRequestedIEHandler;

public final class HandleCustomerDataRequestedIE implements CustomerDataRequestedIEHandler {

    private final CaseOpener caseOpener;

    public HandleCustomerDataRequestedIE(CaseOpener caseOpener) {
        this.caseOpener = caseOpener;
    }

    @Override
    public void handle(CustomerDataRequestedIE event) {
        caseOpener.open(SupportCase.Type.DATA_REQUEST, null, event.customerId());
    }
}
