package com.homa.payment.usecase.port.out;

import com.homa.payment.domain.LedgerEntry;

/**
 * Homa's Ledger of money in and out. It can only be added to: there is no way to change a line or take one away, because
 * payment records are kept for 7 years (Compliance).
 */
public interface Ledger {

    void append(LedgerEntry entry);
}
