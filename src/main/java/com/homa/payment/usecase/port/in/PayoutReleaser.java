package com.homa.payment.usecase.port.in;

/** Sends the payouts that nothing holds back any more. Runs on a schedule. */
public interface PayoutReleaser {

    /** Returns how many payouts were sent. */
    int release();
}
