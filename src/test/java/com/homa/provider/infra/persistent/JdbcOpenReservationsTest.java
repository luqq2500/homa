package com.homa.provider.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.provider.domain.ProviderId;
import com.homa.testsupport.PostgresTestDatabase;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What Provider keeps of the reservations Reservation tells it about. */
class JdbcOpenReservationsTest {

    private static final ProviderId KEMAS_HOME = new ProviderId("kemas-home");
    private static final ProviderId ZAINAB_HOME = new ProviderId("zainab-home");

    private final JdbcOpenReservations openReservations =
            new JdbcOpenReservations(JdbcClient.create(PostgresTestDatabase.freshMigratedSchema()));

    @Test
    @Tag("SETUP-8")
    void aProviderWithNoReservationsHasNoneOpen() {
        assertThat(openReservations.countFor(KEMAS_HOME)).isZero();
    }

    @Test
    @Tag("SETUP-8")
    void everyReservationMadeForAProviderIsOpenForThatProviderOnly() {
        openReservations.opened("reservation-1", KEMAS_HOME);
        openReservations.opened("reservation-2", KEMAS_HOME);
        openReservations.opened("reservation-3", ZAINAB_HOME);

        assertThat(openReservations.countFor(KEMAS_HOME)).isEqualTo(2);
        assertThat(openReservations.countFor(ZAINAB_HOME)).isEqualTo(1);
    }

    @Test
    @Tag("SETUP-8")
    void aReservationToldMadeTwiceCountsOnce() {
        openReservations.opened("reservation-1", KEMAS_HOME);
        openReservations.opened("reservation-1", KEMAS_HOME);

        assertThat(openReservations.countFor(KEMAS_HOME)).isEqualTo(1);
    }

    @Test
    @Tag("SETUP-8")
    void aReservationThatEndedOrWasCompletedIsNoLongerOpen() {
        openReservations.opened("reservation-1", KEMAS_HOME);
        openReservations.opened("reservation-2", KEMAS_HOME);

        openReservations.closedOut("reservation-1", KEMAS_HOME);
        openReservations.closedOut("reservation-1", KEMAS_HOME);

        assertThat(openReservations.countFor(KEMAS_HOME)).isEqualTo(1);
    }

    @Test
    @Tag("SETUP-8")
    void aReservationToldEndedBeforeItWasToldMadeStaysEnded() {
        openReservations.closedOut("reservation-1", KEMAS_HOME);
        openReservations.opened("reservation-1", KEMAS_HOME);

        assertThat(openReservations.countFor(KEMAS_HOME)).isZero();
    }
}
