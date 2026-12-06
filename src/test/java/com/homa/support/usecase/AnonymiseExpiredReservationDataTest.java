package com.homa.support.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReportId;
import com.homa.support.domain.ReportStatus;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import com.homa.support.usecase.dto.AnswerReportRequest;
import com.homa.support.usecase.dto.FileReportRequest;
import com.homa.support.usecase.dto.ResolveReportRequest;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Retention: what a resolved report says goes twelve months after the Protection Window, or when the customer is deleted. */
class AnonymiseExpiredReservationDataTest {

    /** The Protection Window ends on Sunday 13 December 2026 at 14:00 Malaysian time. */
    private static final Instant TWELVE_MONTHS_LATER = Instant.parse("2027-12-13T06:00:00Z");

    private final SupportWorld world = new SupportWorld();

    private String filedPhoto;
    private String answeredPhoto;

    private String aReportWithAnAnswer() {
        world.theSaturdayJobIsRequested();
        world.clockMovesTo(SupportWorld.SATURDAY_10_10);
        filedPhoto = world.uploadsAPhoto(SupportWorld.CUSTOMER, SupportWorld.RESERVATION);
        String reportId = world.fileReport
                .file(new FileReportRequest(
                        SupportWorld.CUSTOMER, SupportWorld.RESERVATION, "PROVIDER_NO_SHOW", "Nobody came", filedPhoto, null, null))
                .reportId();
        answeredPhoto = world.uploadsAPhoto(SupportWorld.PROVIDER, SupportWorld.RESERVATION);
        world.answerReport.answer(new AnswerReportRequest(
                SupportWorld.PROVIDER, reportId, "We were at the door", answeredPhoto, 2.9, 101.7));
        return reportId;
    }

    private void resolve(String reportId) {
        world.resolveReport.resolve(new ResolveReportRequest(reportId, "Settled"));
    }

    private Report report(String reportId) {
        return world.reports.find(new ReportId(reportId)).orElseThrow();
    }

    private void theCustomerIsDeleted() {
        world.customerDataErased.handle(new CustomerDataErasedIE(UUID.randomUUID().toString(), world.clock.instant(), "customer-1"));
    }

    @Test
    void theScheduledJobRemovesTheWordsAndPhotosOfAResolvedReportTwelveMonthsAfterTheWindow() {
        String reportId = aReportWithAnAnswer();
        resolve(reportId);
        world.clockMovesTo(TWELVE_MONTHS_LATER);

        assertThat(world.anonymise.anonymise()).isEqualTo(1);

        Report report = report(reportId);
        assertThat(report.isAnonymised()).isTrue();
        assertThat(report.description()).isEqualTo(Report.REMOVED);
        assertThat(report.media()).isEmpty();
        assertThat(report.answers()).singleElement().satisfies(answer -> {
            assertThat(answer.text()).isEqualTo(Report.REMOVED);
            assertThat(answer.evidence()).isEmpty();
        });
        assertThat(report.status()).isEqualTo(ReportStatus.RESOLVED);
        assertThat(report.resolution()).contains("Settled");
        assertThat(world.media.has(filedPhoto)).isFalse();
        assertThat(world.media.has(answeredPhoto)).isFalse();
    }

    @Test
    void theScheduledJobClearsNothingBeforeTheTwelveMonthsAreOver() {
        String reportId = aReportWithAnAnswer();
        resolve(reportId);
        world.clockMovesTo(TWELVE_MONTHS_LATER.minusSeconds(1));

        assertThat(world.anonymise.anonymise()).isZero();
        assertThat(report(reportId).isAnonymised()).isFalse();
        assertThat(world.media.has(filedPhoto)).isTrue();
        assertThat(world.media.has(answeredPhoto)).isTrue();
    }

    @Test
    void anOpenReportIsKeptWholeUntilItIsResolved() {
        String reportId = aReportWithAnAnswer();
        world.clockMovesTo(TWELVE_MONTHS_LATER.plusSeconds(86_400L * 30));

        assertThat(world.anonymise.anonymise()).isZero();
        assertThat(report(reportId).description()).isEqualTo("Nobody came");
        assertThat(world.media.has(filedPhoto)).isTrue();

        resolve(reportId);

        assertThat(world.anonymise.anonymise()).isEqualTo(1);
    }

    @Test
    void aReportIsClearedOnlyOnce() {
        String reportId = aReportWithAnAnswer();
        resolve(reportId);
        world.clockMovesTo(TWELVE_MONTHS_LATER);
        world.anonymise.anonymise();

        assertThat(world.anonymise.anonymise()).isZero();
    }

    @Test
    void aDeletedCustomersAccountIsForgottenAndTheirResolvedReportsAreCleared() {
        String reportId = aReportWithAnAnswer();
        resolve(reportId);

        theCustomerIsDeleted();

        ReservationFacts facts = world.facts.find(new ReservationId(SupportWorld.RESERVATION)).orElseThrow();
        assertThat(facts.customerAccount()).isEqualTo(ReservationFacts.ERASED_ACCOUNT);
        assertThat(facts.providerAccount()).isEqualTo(SupportWorld.PROVIDER);
        assertThat(report(reportId).isAnonymised()).isTrue();
        assertThat(world.media.has(filedPhoto)).isFalse();
        assertThat(world.media.has(answeredPhoto)).isFalse();
    }

    @Test
    void aDeletedCustomersOpenReportIsKeptUntilItIsResolved() {
        String reportId = aReportWithAnAnswer();

        theCustomerIsDeleted();

        assertThat(report(reportId).isAnonymised()).isFalse();
        assertThat(world.media.has(filedPhoto)).isTrue();
        assertThat(world.media.has(answeredPhoto)).isTrue();
        assertThat(world.facts.find(new ReservationId(SupportWorld.RESERVATION)).orElseThrow().customerAccount())
                .isEqualTo(ReservationFacts.ERASED_ACCOUNT);
    }

    @Test
    void anotherCustomersReservationsAreLeftAlone() {
        String reportId = aReportWithAnAnswer();
        resolve(reportId);

        world.customerDataErased.handle(
                new CustomerDataErasedIE(UUID.randomUUID().toString(), world.clock.instant(), "customer-2"));

        assertThat(report(reportId).isAnonymised()).isFalse();
        assertThat(world.facts.find(new ReservationId(SupportWorld.RESERVATION)).orElseThrow().customerAccount())
                .isEqualTo(SupportWorld.CUSTOMER);
    }

    @Test
    void aResolvedReportWhoseReservationIsNotKnownIsLeftAlone() {
        world.reports.save(Report.restore(
                new ReportId("report-9"),
                new ReservationId("reservation-9"),
                com.homa.support.domain.Party.CUSTOMER,
                com.homa.support.domain.ReportCategory.OTHER,
                "Something happened",
                java.util.Optional.empty(),
                java.util.List.of(),
                Instant.parse("2025-01-01T00:00:00Z"),
                ReportStatus.RESOLVED,
                "Settled",
                Instant.parse("2025-01-02T00:00:00Z"),
                1));
        world.clockMovesTo(TWELVE_MONTHS_LATER);

        assertThat(world.anonymise.anonymise()).isZero();
        assertThat(report("report-9").isAnonymised()).isFalse();
    }
}
