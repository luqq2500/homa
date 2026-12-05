package com.homa.support.domain;

import static com.homa.support.domain.SupportScenes.saturdayAt;
import static com.homa.support.domain.SupportScenes.sundayAt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.support.domain.exception.SupportRuleViolation;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class SuspensionTest {

    private static final ProviderId PROVIDER = new ProviderId("provider-1");

    @Test
    @Tag("REPORT-10")
    void suspensionLastsUntilLifted() {
        Suspension suspension = Suspension.of(PROVIDER, "Confirmed Safety & Misconduct report", saturdayAt(15, 0));

        assertThat(suspension.active()).isTrue();
        assertThat(suspension.providerId()).isEqualTo(PROVIDER);
        assertThat(suspension.suspendedAt()).isEqualTo(saturdayAt(15, 0));
        assertThat(suspension.liftedAt()).isEmpty();

        suspension.lift(sundayAt(9, 0));

        assertThat(suspension.active()).isFalse();
        assertThat(suspension.liftedAt()).contains(sundayAt(9, 0));
    }

    @Test
    @Tag("REPORT-10")
    void aSuspensionNeedsAReasonAndIsLiftedOnlyOnce() {
        assertThatThrownBy(() -> Suspension.of(PROVIDER, " ", saturdayAt(15, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("Say why the provider is suspended");
        assertThatThrownBy(() -> Suspension.of(PROVIDER, null, saturdayAt(15, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("Say why the provider is suspended");

        Suspension suspension = Suspension.of(PROVIDER, "  Three cancellations ", saturdayAt(15, 0));
        suspension.lift(sundayAt(9, 0));

        assertThat(suspension.reason()).isEqualTo("Three cancellations");
        assertThatThrownBy(() -> suspension.lift(sundayAt(10, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("This suspension was lifted already");
        assertThat(suspension.liftedAt()).contains(sundayAt(9, 0));
    }

    @Test
    @Tag("REPORT-10")
    void aStoredSuspensionComesBackAsItWas() {
        Suspension lifted = Suspension.restore(PROVIDER, "Three cancellations", saturdayAt(15, 0), sundayAt(9, 0));
        Suspension active = Suspension.restore(PROVIDER, "Three cancellations", saturdayAt(15, 0), null);

        assertThat(lifted.active()).isFalse();
        assertThat(active.active()).isTrue();
        assertThat(lifted.liftedAt()).contains(sundayAt(9, 0));
    }
}
