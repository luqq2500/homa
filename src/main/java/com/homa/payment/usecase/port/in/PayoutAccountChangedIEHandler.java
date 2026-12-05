package com.homa.payment.usecase.port.in;

import com.homa.ie.events.PayoutAccountChangedIE;

/** Keeps the payout account a provider is paid to. */
public interface PayoutAccountChangedIEHandler {

    void handle(PayoutAccountChangedIE event);
}
