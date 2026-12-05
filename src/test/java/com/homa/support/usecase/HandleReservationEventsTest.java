package com.homa.support.usecase;

import static com.homa.support.usecase.SupportWorld.CUSTOMER;
import static com.homa.support.usecase.SupportWorld.PROVIDER;
import static com.homa.support.usecase.SupportWorld.PROVIDER_ID;
import static com.homa.support.usecase.SupportWorld.RESERVATION;
import static com.homa.support.usecase.SupportWorld.SATURDAY_10_00;
import static com.homa.support.usecase.SupportWorld.SUNDAY_14_00;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import com.homa.support.usecase.exception.ReservationNotFound;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HandleReservationEventsTest {

    private final SupportWorld world = new SupportWorld();

    @Test
    @Tag("REPORT-1")
    void aRequestedReservationTellsSupportItsPartiesAndItsWindow() {
        world.theSaturdayJobIsRequested();

        ReservationFacts facts = world.facts.find(new ReservationId(RESERVATION)).orElseThrow();

        assertThat(facts.customerId().value()).isEqualTo("customer-1");
        assertThat(facts.customerAccount()).isEqualTo(CUSTOMER);
        assertThat(facts.providerId().value()).isEqualTo(PROVIDER_ID);
        assertThat(facts.providerAccount()).isEqualTo(PROVIDER);
        assertThat(facts.jobStart()).isEqualTo(SATURDAY_10_00);
        assertThat(facts.protectionWindowEnd()).isEqualTo(SUNDAY_14_00);
        assertThat(facts.endedBeforeStart()).isFalse();
    }

    @Test
    @Tag("REPORT-1")
    void aReservationToldTwiceIsKeptAsItFirstWas() {
        world.theSaturdayJobIsRequested();
        world.theJobEnds(RESERVATION, "CUSTOMER_CANCELLED", true);
        world.theSaturdayJobIsRequested();

        assertThat(world.facts.find(new ReservationId(RESERVATION)).orElseThrow().endedBeforeStart()).isTrue();
    }

    @Test
    @Tag("REPORT-1")
    void aReservationThatEndedBeforeItsJobHasNoWindowToReportIn() {
        world.theSaturdayJobIsRequested();

        world.theJobEnds(RESERVATION, "CUSTOMER_CANCELLED", true);

        assertThat(world.facts.find(new ReservationId(RESERVATION)).orElseThrow().endedBeforeStart()).isTrue();
    }

    @Test
    @Tag("REPORT-1")
    void aReservationThatEndedAfterItsJobStartedKeepsItsWindow() {
        world.theSaturdayJobIsRequested();

        world.theJobEnds(RESERVATION, "PROVIDER_NO_SHOW", false);

        assertThat(world.facts.find(new ReservationId(RESERVATION)).orElseThrow().endedBeforeStart()).isFalse();
    }

    @Test
    @Tag("REPORT-1")
    void aReservationSupportDoesNotKnowYetIsNotHandledSoItComesAgain() {
        assertThatThrownBy(() -> world.theJobEnds("reservation-9", "CUSTOMER_CANCELLED", true))
                .isInstanceOf(ReservationNotFound.class);
    }
}
