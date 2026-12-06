package com.homa.reservation.domain;

import static com.homa.reservation.domain.ReservationFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.RuleViolation;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CustomerScheduleAndMoneyOutcomeTest {

    private static final TimeInterval SATURDAY_10_TO_14 = ReservationFixtures.SATURDAY_10_TO_14;

    @Test
    @Tag("RES-9")
    void refusesOverlappingReservationsForOneCustomer() {
        // Aisyah can't also reserve another provider for Saturday 12:00.
        CustomerSchedule schedule = CustomerSchedule.of("aisyah").add("res-1", SATURDAY_10_TO_14);

        assertThatThrownBy(() -> schedule.add("res-2", new TimeInterval(at(12, 12, 0), at(12, 15, 0))))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("RES-9"));
        assertThat(schedule.isFree(new TimeInterval(at(12, 12, 0), at(12, 15, 0)))).isFalse();
        assertThat(schedule.isFree(new TimeInterval(at(12, 8, 0), at(12, 11, 0)))).isFalse();
    }

    @Test
    @Tag("RES-9")
    void reservationsThatOnlyTouchDoNotOverlap() {
        CustomerSchedule schedule = CustomerSchedule.of("aisyah").add("res-1", SATURDAY_10_TO_14).add("res-2", new TimeInterval(at(12, 14, 0), at(12, 16, 0)));

        assertThat(schedule.booked()).hasSize(2);
        assertThat(schedule.customerId()).isEqualTo("aisyah");
    }

    @Test
    @Tag("RES-9")
    void anEndedReservationNoLongerTakesTheCustomersTime() {
        CustomerSchedule schedule = CustomerSchedule.of("aisyah").add("res-1", SATURDAY_10_TO_14).add("res-2", new TimeInterval(at(13, 10, 0), at(13, 12, 0)));

        CustomerSchedule freed = schedule.remove("res-1");

        assertThat(freed.isFree(SATURDAY_10_TO_14)).isTrue();
        assertThat(freed.booked()).extracting(CustomerSchedule.Booked::reservationId).containsExactly("res-2");
        assertThat(freed.remove("unknown")).isEqualTo(freed);
    }

    @Test
    @Tag("RES-6")
    @Tag("CNL-5")
    @Tag("CNL-6")
    void refundAndEarningAlwaysAddUpToTotal() {
        Money total = Money.ofSen(22000);

        for (MoneyOutcome outcome : new MoneyOutcome[] {
            MoneyOutcome.fullRefund(total),
            MoneyOutcome.customerPays(total, Money.ofSen(5000)),
            MoneyOutcome.customerPays(total, Money.ofSen(7000)),
            MoneyOutcome.fullPayout(total)
        }) {
            assertThat(outcome.total()).isEqualTo(total);
        }
        assertThat(MoneyOutcome.customerPays(total, Money.ofSen(5000))).isEqualTo(new MoneyOutcome(Money.ofSen(17000), Money.ofSen(5000)));
        assertThat(MoneyOutcome.fullRefund(total)).isEqualTo(new MoneyOutcome(total, Money.ofSen(0)));
        assertThat(MoneyOutcome.fullPayout(total)).isEqualTo(new MoneyOutcome(Money.ofSen(0), total));
    }
}
