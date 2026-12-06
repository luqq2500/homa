package com.homa.payment.usecase.port.in;

import com.homa.ie.events.PayoutAccountChangedIE;

/** The payout account changed: payouts wait until it is verified (PRV-9). */
public interface PayoutAccountChangedIEHandler {

    void handle(PayoutAccountChangedIE event);
}
