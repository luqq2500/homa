package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.usecase.dto.CompleteJobRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Retention: a reservation's address, arrival note and photos go twelve months after its Protection Window, or when the customer is deleted. */
class AnonymiseExpiredReservationDataTest {

    /** The Protection Window ends on Sunday 13 December 2026 at 14:00 Malaysian time. */
    private static final Instant TWELVE_MONTHS_LATER = Instant.parse("2027-12-13T06:00:00Z");

    private final ReservationWorld world = new ReservationWorld();

    private String completedJob() {
        String id = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 5);
        world.completeJob.complete(new CompleteJobRequest(ReservationWorld.AZMAN, id, List.of("photos/kitchen-after")));
        return id;
    }

    private boolean holdsAddress(String id) {
        return !world.reservation(id).isAnonymised();
    }

    @Test
    void theScheduledJobClearsAReservationTwelveMonthsAfterItsProtectionWindow() {
        String id = completedJob();
        world.clockMovesTo(TWELVE_MONTHS_LATER);

        int cleared = world.anonymise.anonymise();

        assertThat(cleared).isEqualTo(1);
        assertThat(world.reservation(id).isAnonymised()).isTrue();
        assertThat(world.reservation(id).afterPhotos()).isEmpty();
        assertThat(world.reservation(id).total()).isEqualTo(Scenes.aisyahsCheckout().total());
    }

    @Test
    void theScheduledJobClearsNothingBeforeTheTwelveMonthsAreOver() {
        String id = completedJob();
        world.clockMovesTo(TWELVE_MONTHS_LATER.minusSeconds(1));

        assertThat(world.anonymise.anonymise()).isZero();
        assertThat(holdsAddress(id)).isTrue();
    }

    @Test
    void theScheduledJobSkipsAReservationInAnOpenReportUntilItIsResolved() {
        String id = completedJob();
        world.reportOpened.handle(new ReportOpenedIE(UUID.randomUUID().toString(), world.clock.instant(), "report-1", id));
        world.clockMovesTo(TWELVE_MONTHS_LATER);

        assertThat(world.anonymise.anonymise()).isZero();
        assertThat(holdsAddress(id)).isTrue();

        world.reportResolved.handle(new ReportResolvedIE(UUID.randomUUID().toString(), world.clock.instant(), "report-1", id));

        assertThat(world.anonymise.anonymise()).isEqualTo(1);
        assertThat(holdsAddress(id)).isFalse();
    }

    @Test
    void aDeletedCustomersEndedReservationsAreClearedAndTheirProfileIsForgotten() {
        String id = completedJob();

        world.customerDataErased.handle(
                new CustomerDataErasedIE(UUID.randomUUID().toString(), world.clock.instant(), Scenes.aisyah().id().value()));

        assertThat(world.reservation(id).isAnonymised()).isTrue();
        assertThat(world.customerProfiles.find(Scenes.aisyah().id())).isEmpty();
    }

    @Test
    void aDeletedCustomersOpenReservationKeepsItsAddress() {
        String id = world.aisyahsJobIsReserved();

        world.customerDataErased.handle(
                new CustomerDataErasedIE(UUID.randomUUID().toString(), world.clock.instant(), Scenes.aisyah().id().value()));

        assertThat(holdsAddress(id)).isTrue();
        assertThat(world.customerProfiles.find(Scenes.aisyah().id())).isEmpty();
    }

    @Test
    void anotherCustomersReservationsAreLeftAlone() {
        String id = completedJob();

        world.customerDataErased.handle(
                new CustomerDataErasedIE(UUID.randomUUID().toString(), world.clock.instant(), Scenes.mei().id().value()));

        assertThat(holdsAddress(id)).isTrue();
        assertThat(world.customerProfiles.find(Scenes.aisyah().id())).isPresent();
        assertThat(new ReservationId(id)).isNotNull();
        assertThat(new CustomerId("x")).isNotNull();
    }
}
