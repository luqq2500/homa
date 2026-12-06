package com.homa.support.usecase.port.in;

import com.homa.ie.events.TransferFailedIE;

/** A payout transfer failed twice: a case opens and is emailed to Support (RES-27, SUP-2). */
public interface TransferFailedIEHandler {

    void handle(TransferFailedIE event);
}
