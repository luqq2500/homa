package com.homa.payment.usecase;

import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.usecase.port.out.Ledger;
import java.util.ArrayList;
import java.util.List;

/** The Ledger kept in memory: lines can be added and read, as in the real one. */
final class InMemoryLedger implements Ledger {

    private final List<LedgerEntry> lines = new ArrayList<>();

    @Override
    public void append(LedgerEntry entry) {
        lines.add(entry);
    }

    List<LedgerEntry> lines() {
        return List.copyOf(lines);
    }

    List<LedgerEntry> lines(LedgerEntry.Kind kind) {
        return lines.stream().filter(line -> line.kind() == kind).toList();
    }
}
