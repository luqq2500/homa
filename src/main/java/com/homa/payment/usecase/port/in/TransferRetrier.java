package com.homa.payment.usecase.port.in;

/** Tries once more the payouts whose transfer failed. Runs on a schedule. */
public interface TransferRetrier {

    /** Returns how many payouts were sent. */
    int retry();
}
