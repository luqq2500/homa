package com.homa.payment.usecase;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.MalaysiaTime;
import com.homa.kernel.Money;
import com.homa.payment.domain.Ledger;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.Refund;
import com.homa.payment.usecase.exception.RefundRejected;
import com.homa.payment.usecase.exception.TransferRejected;
import com.homa.payment.usecase.port.out.LedgerRepository;
import com.homa.payment.usecase.port.out.OpenReportCounts;
import com.homa.payment.usecase.port.out.PaymentGateway;
import com.homa.payment.usecase.port.out.PaymentIEPublisher;
import com.homa.payment.usecase.port.out.PaymentNotifier;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.PayoutAccounts;
import com.homa.payment.usecase.port.out.PayoutRepository;
import com.homa.payment.usecase.port.out.PayoutTransferer;
import com.homa.payment.usecase.port.out.RefundRepository;
import com.homa.payment.usecase.port.out.RefundSender;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** In-memory fakes of every out-port of the Payment context, and a clock the test can move. */
final class PaymentWorld {

    static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(MalaysiaTime.ZONE).toInstant();
    }

    Instant now = at(7, 20, 0);

    final Clock clock = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    final Map<String, Payment> payments = new LinkedHashMap<>();
    final List<Refund> refunds = new ArrayList<>();
    final Map<String, Payout> payouts = new LinkedHashMap<>();
    final List<LedgerEntry> ledgerEntries = new ArrayList<>();
    final Map<String, Boolean> accounts = new HashMap<>();
    final Map<String, Integer> openReports = new HashMap<>();
    final List<String> sentRefunds = new ArrayList<>();
    final List<String> transfers = new ArrayList<>();
    final List<String> notices = new ArrayList<>();
    final List<IntegrationEvent> events = new ArrayList<>();
    final Set<String> failingRefunds = new HashSet<>();
    int failingTransfers;

    final PaymentRepository paymentRepository = new PaymentRepository() {
        @Override
        public void save(Payment payment) {
            payments.put(payment.checkoutId(), payment);
        }

        @Override
        public Optional<Payment> find(String checkoutId) {
            return Optional.ofNullable(payments.get(checkoutId));
        }
    };
    final RefundRepository refundRepository = refunds::add;
    final PayoutRepository payoutRepository = new PayoutRepository() {
        @Override
        public void save(Payout payout) {
            payouts.put(payout.id(), payout);
        }

        @Override
        public List<Payout> ofReservation(String reservationId) {
            return payouts.values().stream().filter(p -> p.reservationId().equals(reservationId)).toList();
        }

        @Override
        public List<Payout> waiting() {
            return payouts.values().stream().filter(p -> p.status() == Payout.Status.WAITING).toList();
        }

        @Override
        public List<Payout> retryPending() {
            return payouts.values().stream().filter(p -> p.status() == Payout.Status.RETRY_PENDING).toList();
        }

        @Override
        public List<Payout> ofProvider(String providerId) {
            return payouts.values().stream().filter(p -> p.providerId().equals(providerId)).toList();
        }
    };
    final LedgerRepository ledgerRepository = new LedgerRepository() {
        @Override
        public void append(LedgerEntry entry) {
            ledgerEntries.add(entry);
        }

        @Override
        public Ledger ofProvider(String providerId) {
            return new Ledger(ledgerEntries.stream().filter(e -> e.providerId().equals(providerId)).toList());
        }
    };
    final PayoutAccounts payoutAccounts = new PayoutAccounts() {
        @Override
        public boolean isVerified(String providerId) {
            return accounts.getOrDefault(providerId, false);
        }

        @Override
        public void save(String providerId, boolean verified) {
            accounts.put(providerId, verified);
        }
    };
    final OpenReportCounts openReportCounts = new OpenReportCounts() {
        @Override
        public int of(String reservationId) {
            return openReports.getOrDefault(reservationId, 0);
        }

        @Override
        public void opened(String reservationId) {
            openReports.merge(reservationId, 1, Integer::sum);
        }

        @Override
        public void resolved(String reservationId) {
            openReports.merge(reservationId, -1, (a, b) -> Math.max(0, a + b));
        }
    };
    final PaymentGateway gateway = (checkoutId, amount) -> "secret-for-" + checkoutId + "-" + amount.sen();
    final RefundSender refundSender = (chargeId, amount) -> {
        if (failingRefunds.contains(chargeId)) {
            throw new RefundRejected("card expired");
        }
        sentRefunds.add(chargeId + " " + amount.sen());
    };
    final PayoutTransferer transferer = (providerId, amount, payoutId) -> {
        if (failingTransfers > 0) {
            failingTransfers--;
            throw new TransferRejected("bounced");
        }
        transfers.add(providerId + " " + amount.sen());
    };
    final PaymentNotifier notifier = new PaymentNotifier() {
        @Override
        public void customerToldPaymentRefunded(String customerId, String checkoutId) {
            notices.add("customer " + customerId + " told payment refunded " + checkoutId);
        }

        @Override
        public void providerToldPayoutSent(String providerId, Payout payout) {
            notices.add("provider " + providerId + " told payout sent " + payout.net().sen());
        }
    };
    final PaymentIEPublisher publisher = events::add;

    final RefundIssuer refundIssuer = new RefundIssuer(refundRepository, refundSender, ledgerRepository, publisher, clock);

    /** Aisyah's checkout of RM220 is due, with the 15.5% platform fee shown at checkout. */
    Payment checkoutDue(String checkoutId) {
        Payment payment = Payment.due(checkoutId, "aisyah", "kemas-home", Money.ofSen(22000), 1550);
        payments.put(checkoutId, payment);
        return payment;
    }

    /** Aisyah's RM220 is confirmed and held. */
    Payment held(String checkoutId, String chargeId) {
        Payment payment = checkoutDue(checkoutId).confirm(chargeId, Money.ofSen(22000), at(7, 20, 0)).payment();
        payments.put(checkoutId, payment);
        return payment;
    }

    <T extends IntegrationEvent> List<T> published(Class<T> type) {
        return events.stream().filter(type::isInstance).map(type::cast).toList();
    }

    <T extends IntegrationEvent> T onlyPublished(Class<T> type) {
        List<T> found = published(type);
        if (found.size() != 1) {
            throw new AssertionError("Expected one " + type.getSimpleName() + " but found " + found.size() + ": " + events);
        }
        return found.get(0);
    }

    Optional<LedgerEntry> ledgerEntry(LedgerEntry.Kind kind) {
        return ledgerEntries.stream().filter(e -> e.kind() == kind).findFirst();
    }
}
