package com.homa.payment.domain;

/** What a confirmed payment means for its checkout. */
public enum Confirmation {
    /** The first confirmed payment of the checkout: it counts, and the money is held (RES-13, PAID-1). */
    COUNTED,
    /** A later confirmed payment of a checkout that is already paid: it is refunded in full at once (RES-13). */
    REFUND_AT_ONCE,
    /** The payment provider told Homa about this payment again, and Homa already has it. Nothing changes. */
    ALREADY_RECORDED
}
