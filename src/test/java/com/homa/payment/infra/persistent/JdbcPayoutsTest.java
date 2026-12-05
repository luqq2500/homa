package com.homa.payment.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.PayoutStatus;
import com.homa.payment.domain.Percentage;
import com.homa.payment.domain.ProviderId;
import com.homa.payment.domain.ReservationId;
import com.homa.shared.persistence.ConcurrentChange;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What Payment keeps of a payout in Postgres, and how two changes to it that race are told apart. */
class JdbcPayoutsTest {

    private static final Instant SUNDAY_14_00 = Instant.parse("2026-12-13T06:00:00Z");
    private static final ReservationId RESERVATION = new ReservationId("reservation-1");
    private static final ProviderId KEMAS_HOME = new ProviderId("kemas-home");

    private final JdbcClient jdbc = JdbcClient.create(PostgresTestDatabase.freshMigratedSchema());
    private final JdbcPayouts payouts = new JdbcPayouts(jdbc);

    private static Payout owed(String reservation, Money earning, Instant windowEnd) {
        return Payout.waitingFor(new ReservationId(reservation), KEMAS_HOME, earning, windowEnd);
    }

    @Test
    @Tag("PAID-2")
    void everyRepositoryRoundTripsItsAggregate() {
        payouts.save(owed("reservation-1", Money.ofRinggit(220), SUNDAY_14_00));

        Payout found = payouts.find(RESERVATION).orElseThrow();

        assertThat(found.reservationId()).isEqualTo(RESERVATION);
        assertThat(found.providerId()).isEqualTo(KEMAS_HOME);
        assertThat(found.earning()).isEqualTo(Money.ofRinggit(220));
        assertThat(found.platformFee()).isEqualTo(new Percentage(1_550));
        assertThat(found.protectionWindowEnd()).isEqualTo(SUNDAY_14_00);
        assertThat(found.openReports()).isZero();
        assertThat(found.status()).isEqualTo(PayoutStatus.WAITING);
        assertThat(found.version()).isEqualTo(1);
    }

    @Test
    @Tag("PAID-2")
    void aReservationWithoutAPayoutHasNone() {
        assertThat(payouts.find(RESERVATION)).isEmpty();
    }

    @Test
    @Tag("PAID-3")
    void aPayoutKeepsTheFeeItWasMadeWithWhateverTheFeeIsLater() {
        payouts.save(Payout.restore(
                RESERVATION, KEMAS_HOME, Money.ofRinggit(220), new Percentage(1_000), SUNDAY_14_00, 0, PayoutStatus.WAITING, 0));

        assertThat(payouts.find(RESERVATION).orElseThrow().platformFee()).isEqualTo(new Percentage(1_000));
    }

    @Test
    @Tag("PAID-6")
    void aChangeToAPayoutIsKeptWithItsOpenReportsAndStatus() {
        payouts.save(owed("reservation-1", Money.ofRinggit(220), SUNDAY_14_00));
        Payout loaded = payouts.find(RESERVATION).orElseThrow();
        loaded.reportOpened();
        loaded.transferFailed();
        payouts.save(loaded);

        Payout found = payouts.find(RESERVATION).orElseThrow();

        assertThat(found.openReports()).isEqualTo(1);
        assertThat(found.status()).isEqualTo(PayoutStatus.RETRYING);
        assertThat(found.version()).isEqualTo(2);
    }

    @Test
    @Tag("PAID-2")
    void aPayoutAddedTwiceForTheSameReservationIsRefusedAsAConcurrentChange() {
        payouts.save(owed("reservation-1", Money.ofRinggit(220), SUNDAY_14_00));

        assertThatThrownBy(() -> payouts.save(owed("reservation-1", Money.ofRinggit(220), SUNDAY_14_00)))
                .isInstanceOf(ConcurrentChange.class);
    }

    @Test
    @Tag("PAID-2")
    void aPayoutIsSentOnceWhenTwoRunsMeetTheSameOne() {
        payouts.save(owed("reservation-1", Money.ofRinggit(220), SUNDAY_14_00));
        Payout first = payouts.find(RESERVATION).orElseThrow();
        Payout second = payouts.find(RESERVATION).orElseThrow();
        first.sent();
        payouts.save(first);
        second.sent();

        assertThatThrownBy(() -> payouts.save(second)).isInstanceOf(ConcurrentChange.class);
        assertThat(payouts.find(RESERVATION).orElseThrow().status()).isEqualTo(PayoutStatus.RELEASED);
    }

    @Test
    @Tag("PAID-2")
    void thePayoutsWhoseProtectionWindowHasEndedWithNoOpenReportAreTheOnesToSend() {
        payouts.save(owed("reservation-1", Money.ofRinggit(220), SUNDAY_14_00));
        payouts.save(owed("reservation-2", Money.ofRinggit(100), SUNDAY_14_00.plusSeconds(60)));
        payouts.save(owed("reservation-3", Money.ofRinggit(50), SUNDAY_14_00.minusSeconds(60)));

        assertThat(payouts.findWaitingToBeSent(SUNDAY_14_00.minusSeconds(61))).isEmpty();
        assertThat(payouts.findWaitingToBeSent(SUNDAY_14_00))
                .extracting(payout -> payout.reservationId().value())
                .containsExactly("reservation-3", "reservation-1");
        assertThat(payouts.findWaitingToBeSent(SUNDAY_14_00.plusSeconds(60)))
                .extracting(payout -> payout.reservationId().value())
                .containsExactly("reservation-3", "reservation-1", "reservation-2");
    }

    @Test
    @Tag("PAID-2")
    void aPayoutWithAnOpenReportIsNotOneToSend() {
        payouts.save(owed("reservation-1", Money.ofRinggit(220), SUNDAY_14_00));
        Payout loaded = payouts.find(RESERVATION).orElseThrow();
        loaded.reportOpened();
        payouts.save(loaded);

        assertThat(payouts.findWaitingToBeSent(SUNDAY_14_00.plusSeconds(3_600))).isEmpty();
    }

    @Test
    @Tag("PAID-6")
    void onlyThePayoutsThatFailedOnceAreTheOnesToTryAgain() {
        payouts.save(owed("reservation-1", Money.ofRinggit(220), SUNDAY_14_00));
        payouts.save(owed("reservation-2", Money.ofRinggit(100), SUNDAY_14_00));
        payouts.save(owed("reservation-3", Money.ofRinggit(50), SUNDAY_14_00));
        Payout failedOnce = payouts.find(new ReservationId("reservation-2")).orElseThrow();
        failedOnce.transferFailed();
        payouts.save(failedOnce);
        Payout failedTwice = payouts.find(new ReservationId("reservation-3")).orElseThrow();
        failedTwice.transferFailed();
        failedTwice.transferFailed();
        payouts.save(failedTwice);

        assertThat(payouts.findRetrying()).extracting(payout -> payout.reservationId().value()).containsExactly("reservation-2");
        assertThat(payouts.findWaitingToBeSent(SUNDAY_14_00.plusSeconds(1)))
                .extracting(payout -> payout.reservationId().value())
                .containsExactly("reservation-1");
    }
}
