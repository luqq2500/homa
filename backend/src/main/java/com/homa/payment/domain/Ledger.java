package com.homa.payment.domain;

import com.homa.kernel.MalaysiaTime;
import com.homa.kernel.Money;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Homa's append-only record of money, kept 7 years (Compliance list). Entries are added, never changed. */
public record Ledger(List<LedgerEntry> entries) {

    public Ledger {
        entries = List.copyOf(entries);
    }

    public static Ledger empty() {
        return new Ledger(List.of());
    }

    public Ledger append(LedgerEntry entry) {
        List<LedgerEntry> next = new ArrayList<>(entries);
        next.add(entry);
        return new Ledger(next);
    }

    /** What was paid to a provider in a month, in Malaysian time (ERN-3). */
    public Money paidTo(String providerId, YearMonth month) {
        return entries.stream()
                .filter(e -> e.kind() == LedgerEntry.Kind.PAYOUT_PAID && e.providerId().equals(providerId))
                .filter(e -> YearMonth.from(e.at().atZone(MalaysiaTime.ZONE)).equals(month))
                .map(LedgerEntry::amount)
                .reduce(Money.ofSen(0), Money::plus);
    }
}
