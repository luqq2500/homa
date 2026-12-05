package com.homa.reservation.domain;

import static com.homa.reservation.domain.Scenes.saturday;
import static com.homa.reservation.domain.Scenes.saturdayAt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.CannotReserve;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HomeownerScheduleTest {

    private final HomeownerSchedule aisyah = HomeownerSchedule.empty(Scenes.aisyah().id());

    @Test
    @Tag("RES-11")
    void aisyahCannotAlsoReserveAnotherProviderForSaturdayTwelveWhenSheHasTenToTwo() {
        aisyah.claim(ReservationId.generate(), saturday(10, 14));

        TimeInterval twelveToThree = new TimeInterval(saturdayAt(12, 0), saturdayAt(15, 0));

        assertThatThrownBy(() -> aisyah.ensureFree(twelveToThree))
                .isInstanceOfSatisfying(CannotReserve.class, e -> {
                    assertThat(e.reason()).isEqualTo(RejectionReason.HOMEOWNER_BUSY);
                    assertThat(e.getMessage()).isEqualTo("You already have a reservation that overlaps that time");
                });
        assertThatThrownBy(() -> aisyah.claim(ReservationId.generate(), twelveToThree)).isInstanceOf(CannotReserve.class);
        assertThat(aisyah.held()).hasSize(1);
    }

    @Test
    @Tag("RES-11")
    void aReservationThatStartsWhenAnotherEndsDoesNotOverlap() {
        aisyah.claim(ReservationId.generate(), saturday(10, 14));

        assertThatCode(() -> aisyah.ensureFree(saturday(14, 16))).doesNotThrowAnyException();
        assertThatCode(() -> aisyah.ensureFree(saturday(8, 10))).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-11")
    void theBufferIsTheProvidersConcernAndNotCountedAgainstTheHomeowner() {
        aisyah.claim(ReservationId.generate(), saturday(8, 10));

        assertThatCode(() -> aisyah.claim(ReservationId.generate(), saturday(10, 12))).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-11")
    void whenAReservationEndsAisyahCanReserveThatTimeAgain() {
        ReservationId first = ReservationId.generate();
        aisyah.claim(first, saturday(10, 14));

        aisyah.release(first);

        assertThat(aisyah.held()).isEmpty();
        assertThatCode(() -> aisyah.claim(ReservationId.generate(), saturday(10, 14))).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-11")
    void claimingTheSameReservationTwiceHoldsItOnce() {
        ReservationId first = ReservationId.generate();

        aisyah.claim(first, saturday(10, 14));
        aisyah.claim(first, saturday(10, 14));

        assertThat(aisyah.held()).containsOnlyKeys(first);
    }

    @Test
    @Tag("RES-11")
    void releasingAReservationThatHoldsNothingChangesNothing() {
        ReservationId first = ReservationId.generate();
        aisyah.claim(first, saturday(10, 14));

        aisyah.release(ReservationId.generate());

        assertThat(aisyah.held()).containsOnlyKeys(first);
    }

    @Test
    void aScheduleRestoredFromStorageHoldsWhatItHeld() {
        ReservationId first = ReservationId.generate();
        aisyah.claim(first, saturday(10, 14));

        HomeownerSchedule restored = HomeownerSchedule.restore(aisyah.homeownerId(), Map.copyOf(aisyah.held()), 5);

        assertThat(restored.version()).isEqualTo(5);
        assertThat(restored.homeownerId()).isEqualTo(Scenes.aisyah().id());
        assertThat(restored.held()).containsOnlyKeys(first);
        assertThatThrownBy(() -> restored.ensureFree(saturday(10, 14))).isInstanceOf(CannotReserve.class);
    }

    @Test
    void aSchedulesHeldTimeCannotBeChangedFromOutside() {
        assertThatThrownBy(() -> aisyah.held().put(ReservationId.generate(), saturday(10, 14)))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
