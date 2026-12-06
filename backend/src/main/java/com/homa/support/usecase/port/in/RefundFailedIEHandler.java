package com.homa.support.usecase.port.in;

import com.homa.ie.events.RefundFailedIE;

/** A refund failed: a case opens and is emailed to Support (CNL-9, SUP-2). */
public interface RefundFailedIEHandler {

    void handle(RefundFailedIE event);
}
