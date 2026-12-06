package com.homa.support.usecase;

import static com.homa.support.usecase.SupportWorld.CUSTOMER;
import static com.homa.support.usecase.SupportWorld.PROVIDER;
import static com.homa.support.usecase.SupportWorld.RESERVATION;
import static com.homa.support.usecase.SupportWorld.SATURDAY_10_10;
import static com.homa.support.usecase.SupportWorld.STRANGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ReportOpenedIE;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReportId;
import com.homa.support.domain.exception.SupportRuleViolation;
import com.homa.support.usecase.dto.AnswerReportRequest;
import com.homa.support.usecase.dto.FileReportRequest;
import com.homa.support.usecase.dto.FileReportResponse;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.exception.ReservationNotFound;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The customer and the provider of the Saturday job file and answer reports. */
class PartyReportTest {

    private final SupportWorld world = new SupportWorld();

    @BeforeEach
    void theJobHasStarted() {
        world.theSaturdayJobIsRequested();
        world.clockMovesTo(SATURDAY_10_10);
    }

    private FileReportRequest damageBy(String account) {
        return new FileReportRequest(account, RESERVATION, "PROPERTY_DAMAGE", "Vase cracked", null, null, null);
    }

    @Test
    @Tag("REPORT-2")
    void onlyThePartiesOfAReservationCanReport() {
        assertThatThrownBy(() -> world.fileReport.file(damageBy(STRANGER)))
                .isInstanceOf(ReservationNotFound.class)
                .hasMessage("There is no reservation reservation-1 for you");
        assertThatThrownBy(() -> world.fileReport.file(new FileReportRequest(
                        CUSTOMER, "reservation-9", "OTHER", "Anything", null, null, null)))
                .isInstanceOf(ReservationNotFound.class);

        assertThat(world.reports.count()).isZero();
        assertThat(world.publisher.published()).isEmpty();
    }

    @Test
    @Tag("REPORT-2")
    void filingAReportOpensItAndTellsPayment() {
        FileReportResponse response = world.fileReport.file(damageBy(CUSTOMER));

        assertThat(response.reservationId()).isEqualTo(RESERVATION);
        assertThat(response.category()).isEqualTo("PROPERTY_DAMAGE");
        assertThat(response.status()).isEqualTo("OPEN");
        Report stored = world.reports.find(new ReportId(response.reportId())).orElseThrow();
        assertThat(stored.filer().name()).isEqualTo("CUSTOMER");
        assertThat(world.publisher.published(ReportOpenedIE.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.reportId()).isEqualTo(response.reportId());
                    assertThat(event.reservationId()).isEqualTo(RESERVATION);
                    assertThat(event.occurredAt()).isEqualTo(SATURDAY_10_10);
                    assertThat(event.eventId()).isNotBlank();
                });
    }

    @Test
    @Tag("REPORT-2")
    void theProviderIsKnownByItsAccountWhenItFilesAReport() {
        String photo = world.uploadsAPhoto(PROVIDER, RESERVATION);
        FileReportResponse response = world.fileReport.file(new FileReportRequest(
                PROVIDER, RESERVATION, "CUSTOMER_NO_SHOW", "Nobody answered", photo, 2.9, 101.7));

        Report stored = world.reports.find(new ReportId(response.reportId())).orElseThrow();
        assertThat(stored.filer().name()).isEqualTo("PROVIDER");
        assertThat(stored.media().orElseThrow().location()).isPresent();
    }

    @Test
    @Tag("REPORT-3")
    void aReportThatBreaksARuleIsRefusedAndNothingIsKept() {
        assertThatThrownBy(() -> world.fileReport.file(
                        new FileReportRequest(CUSTOMER, RESERVATION, "PROPERTY_DAMAGE", " ", null, null, null)))
                .isInstanceOf(SupportRuleViolation.class);
        assertThatThrownBy(() -> world.fileReport.file(
                        new FileReportRequest(CUSTOMER, RESERVATION, null, "Vase cracked", null, null, null)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("A report needs a category");
        assertThatIllegalArgumentException().isThrownBy(() -> world.fileReport.file(
                new FileReportRequest(CUSTOMER, RESERVATION, "NOT_A_CATEGORY", "Vase cracked", null, null, null)));
        assertThatIllegalArgumentException().isThrownBy(() -> world.fileReport.file(
                new FileReportRequest(CUSTOMER, RESERVATION, "OTHER", "Vase cracked", "photos/vase.jpg", 2.9, null)));
        assertThatIllegalArgumentException().isThrownBy(() -> world.fileReport.file(
                new FileReportRequest(CUSTOMER, RESERVATION, "OTHER", "Vase cracked", "photos/vase.jpg", null, 101.7)));

        assertThat(world.reports.count()).isZero();
        assertThat(world.publisher.published()).isEmpty();
    }

    @Test
    @Tag("REPORT-3")
    void aPhotoWithoutALocationIsKeptAsItIs() {
        String photo = world.uploadsAPhoto(CUSTOMER, RESERVATION);
        FileReportResponse response = world.fileReport.file(
                new FileReportRequest(CUSTOMER, RESERVATION, "OTHER", "Vase cracked", photo, null, null));

        var media = world.reports.find(new ReportId(response.reportId())).orElseThrow().media().orElseThrow();
        assertThat(media.photo()).isEqualTo(photo);
        assertThat(media.location()).isEmpty();
    }

    @Test
    @Tag("REPORT-1")
    void aReservationThatEndedBeforeItsJobCannotBeReported() {
        world.theJobEnds(RESERVATION, "CUSTOMER_CANCELLED", true);

        assertThatThrownBy(() -> world.fileReport.file(damageBy(CUSTOMER)))
                .isInstanceOf(SupportRuleViolation.class);
    }

    @Test
    @Tag("REPORT-1")
    void aReservationThatEndedAfterItsJobStartedCanStillBeReported() {
        world.theJobEnds(RESERVATION, "CUSTOMER_CANCELLED", false);

        assertThat(world.fileReport.file(damageBy(CUSTOMER)).status()).isEqualTo("OPEN");
    }

    @Test
    @Tag("REPORT-5")
    void theOtherSideAnswersAReport() {
        FileReportResponse filed = world.theCustomerReportsTheProviderDidNotCome();

        String photo = world.uploadsAPhoto(PROVIDER, RESERVATION);

        var answered = world.answerReport.answer(new AnswerReportRequest(
                PROVIDER, filed.reportId(), "We were at the door at 9:55", photo, 2.9, 101.7));

        assertThat(answered.answers()).isEqualTo(1);
        Report stored = world.reports.find(new ReportId(filed.reportId())).orElseThrow();
        assertThat(stored.answers().get(0).evidence().orElseThrow().location()).isPresent();
        assertThat(stored.answers().get(0).at()).isEqualTo(SATURDAY_10_10);
    }

    @Test
    @Tag("REPORT-5")
    void theFilerOfAReportCannotAnswerItself() {
        FileReportResponse filed = world.theCustomerReportsTheProviderDidNotCome();

        assertThatThrownBy(() -> world.answerReport.answer(
                        new AnswerReportRequest(CUSTOMER, filed.reportId(), "More words", null, null, null)))
                .isInstanceOf(SupportRuleViolation.class);
        assertThat(world.reports.find(new ReportId(filed.reportId())).orElseThrow().answers()).isEmpty();
    }

    @Test
    @Tag("REPORT-5")
    void aReportCannotBeAnsweredByAStrangerOrWhenItDoesNotExist() {
        FileReportResponse filed = world.theCustomerReportsTheProviderDidNotCome();

        assertThatThrownBy(() -> world.answerReport.answer(
                        new AnswerReportRequest(STRANGER, filed.reportId(), "Hello", null, null, null)))
                .isInstanceOf(ReportNotFound.class)
                .hasMessage("There is no report " + filed.reportId() + " for you");
        assertThatThrownBy(() -> world.answerReport.answer(
                        new AnswerReportRequest(PROVIDER, "report-9", "Hello", null, null, null)))
                .isInstanceOf(ReportNotFound.class);
    }
}
