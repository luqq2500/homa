package com.homa.support.usecase;

import static com.homa.support.usecase.SupportWorld.PROVIDER_ID;
import static com.homa.support.usecase.SupportWorld.SATURDAY_10_10;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.ie.events.ProviderSuspensionLiftedIE;
import com.homa.support.domain.ProviderId;
import com.homa.support.domain.exception.SupportRuleViolation;
import com.homa.support.usecase.dto.ConfirmNoShowRequest;
import com.homa.support.usecase.dto.LiftSuspensionRequest;
import com.homa.support.usecase.dto.ReviewProviderRequest;
import com.homa.support.usecase.dto.ReviewProviderResponse;
import com.homa.support.usecase.dto.SuspendProviderRequest;
import com.homa.support.usecase.exception.ProviderAlreadySuspended;
import com.homa.support.usecase.exception.ProviderNotFound;
import com.homa.support.usecase.exception.SuspensionNotFound;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Support looks at a provider's cancellations and no-shows, then suspends it and lifts the suspension. */
class SupportSuspensionTest {

    private final SupportWorld world = new SupportWorld();

    @BeforeEach
    void theProviderHasAReservation() {
        world.theSaturdayJobIsRequested();
    }

    private void theProviderDidNotComeToTwoJobs() {
        world.theJobIsRequested("reservation-2");
        world.clockMovesTo(SATURDAY_10_10);
        for (String reservation : new String[] {"reservation-1", "reservation-2"}) {
            var filed = world.fileReport.file(new com.homa.support.usecase.dto.FileReportRequest(
                    SupportWorld.CUSTOMER, reservation, "PROVIDER_NO_SHOW", "Nobody came", null, null, null));
            world.confirmNoShow.confirm(new ConfirmNoShowRequest(filed.reportId()));
        }
    }

    @Test
    @Tag("REPORT-10")
    @Tag("HANDLE-2")
    void supportSeesCancellationsAndNoShowsBeforeSuspending() {
        world.theJobIsRequested("reservation-3");
        world.theJobEnds("reservation-3", "PROVIDER_CANCELLED", true);
        theProviderDidNotComeToTwoJobs();

        ReviewProviderResponse review = world.reviewProvider.review(new ReviewProviderRequest(PROVIDER_ID));

        assertThat(review.providerId()).isEqualTo(PROVIDER_ID);
        assertThat(review.suspended()).isFalse();
        assertThat(review.noShows()).isEqualTo(2);
        assertThat(review.cancellations()).isEqualTo(1);
        assertThat(review.incidents())
                .extracting(ReviewProviderResponse.Incident::kind, ReviewProviderResponse.Incident::reservationId)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("CANCELLATION", "reservation-3"),
                        org.assertj.core.groups.Tuple.tuple("NO_SHOW", "reservation-1"),
                        org.assertj.core.groups.Tuple.tuple("NO_SHOW", "reservation-2"));
    }

    @Test
    @Tag("REPORT-10")
    void suspensionCancellationsDoNotCountAsProviderCancellations() {
        world.theJobEnds("reservation-1", "SUSPENDED", true);
        world.theJobIsRequested("reservation-2");
        world.theJobEnds("reservation-2", "CUSTOMER_CANCELLED", true);

        ReviewProviderResponse review = world.reviewProvider.review(new ReviewProviderRequest(PROVIDER_ID));

        assertThat(review.cancellations()).isZero();
        assertThat(review.noShows()).isZero();
        assertThat(review.incidents()).isEmpty();
    }

    @Test
    @Tag("REPORT-10")
    void aCancellationIsCountedOnceWhateverTimesTheEventComes() {
        world.theJobEnds("reservation-1", "PROVIDER_CANCELLED", true);
        world.theJobEnds("reservation-1", "PROVIDER_CANCELLED", true);

        assertThat(world.reviewProvider.review(new ReviewProviderRequest(PROVIDER_ID)).cancellations()).isEqualTo(1);
    }

    @Test
    @Tag("REPORT-10")
    void aProviderSupportKnowsNothingOfCannotBeReviewedOrSuspended() {
        assertThatThrownBy(() -> world.reviewProvider.review(new ReviewProviderRequest("provider-9")))
                .isInstanceOf(ProviderNotFound.class);
        assertThatThrownBy(() -> world.suspendProvider.suspend(new SuspendProviderRequest("provider-9", "Reason")))
                .isInstanceOf(ProviderNotFound.class);
        assertThat(world.publisher.published()).isEmpty();
    }

    @Test
    @Tag("REPORT-10")
    @Tag("REPORT-11")
    void suspendingAProviderPublishesItAndShowsItSuspended() {
        world.clockMovesTo(SATURDAY_10_10);

        var suspended = world.suspendProvider.suspend(new SuspendProviderRequest(PROVIDER_ID, "Two no-shows in a month"));

        assertThat(suspended.suspendedAt()).isEqualTo(SATURDAY_10_10);
        assertThat(world.publisher.published(ProviderSuspendedIE.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.providerId()).isEqualTo(PROVIDER_ID);
                    assertThat(event.reason()).isEqualTo("Two no-shows in a month");
                    assertThat(event.occurredAt()).isEqualTo(SATURDAY_10_10);
                });
        assertThat(world.suspensions.findActive(new ProviderId(PROVIDER_ID))).isPresent();
        assertThat(world.reviewProvider.review(new ReviewProviderRequest(PROVIDER_ID)).suspended()).isTrue();
    }

    @Test
    @Tag("REPORT-10")
    void aSuspendedProviderIsNotSuspendedAgainAndNeedsAReason() {
        assertThatThrownBy(() -> world.suspendProvider.suspend(new SuspendProviderRequest(PROVIDER_ID, " ")))
                .isInstanceOf(SupportRuleViolation.class);
        world.suspendProvider.suspend(new SuspendProviderRequest(PROVIDER_ID, "Two no-shows"));

        assertThatThrownBy(() -> world.suspendProvider.suspend(new SuspendProviderRequest(PROVIDER_ID, "Again")))
                .isInstanceOf(ProviderAlreadySuspended.class);
        assertThat(world.publisher.published(ProviderSuspendedIE.class)).hasSize(1);
        assertThat(world.suspensions.count()).isEqualTo(1);
    }

    @Test
    @Tag("REPORT-10")
    void liftingASuspensionPublishesItAndAllowsASecondSuspensionLater() {
        world.suspendProvider.suspend(new SuspendProviderRequest(PROVIDER_ID, "Two no-shows"));
        world.clockMovesTo(SATURDAY_10_10);

        var lifted = world.liftSuspension.lift(new LiftSuspensionRequest(PROVIDER_ID));

        assertThat(lifted.liftedAt()).isEqualTo(SATURDAY_10_10);
        assertThat(world.publisher.published(ProviderSuspensionLiftedIE.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.providerId()).isEqualTo(PROVIDER_ID);
                    assertThat(event.occurredAt()).isEqualTo(SATURDAY_10_10);
                });
        assertThat(world.reviewProvider.review(new ReviewProviderRequest(PROVIDER_ID)).suspended()).isFalse();
        world.suspendProvider.suspend(new SuspendProviderRequest(PROVIDER_ID, "A new reason"));
        assertThat(world.suspensions.count()).isEqualTo(2);
    }

    @Test
    @Tag("REPORT-10")
    void aProviderThatIsNotSuspendedHasNothingToLift() {
        assertThatThrownBy(() -> world.liftSuspension.lift(new LiftSuspensionRequest(PROVIDER_ID)))
                .isInstanceOf(SuspensionNotFound.class);
        assertThat(world.publisher.published()).isEmpty();
    }
}
