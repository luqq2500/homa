package com.homa.support.usecase;

import static com.homa.support.usecase.SupportWorld.CUSTOMER;
import static com.homa.support.usecase.SupportWorld.PROVIDER;
import static com.homa.support.usecase.SupportWorld.PROVIDER_ID;
import static com.homa.support.usecase.SupportWorld.RESERVATION;
import static com.homa.support.usecase.SupportWorld.SATURDAY_10_10;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.NoShowConfirmedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.support.domain.ProviderId;
import com.homa.support.domain.ReportId;
import com.homa.support.domain.ReportStatus;
import com.homa.support.domain.ReservationId;
import com.homa.support.domain.exception.SupportRuleViolation;
import com.homa.support.usecase.dto.ConfirmNoShowRequest;
import com.homa.support.usecase.dto.ConfirmNoShowResponse;
import com.homa.support.usecase.dto.FileReportRequest;
import com.homa.support.usecase.dto.FileReportResponse;
import com.homa.support.usecase.dto.ResolveReportRequest;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.exception.ReservationNotFound;
import com.homa.support.usecase.port.out.ProviderIncidents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Support resolves reports and confirms no-shows. */
class SupportDecisionsTest {

    private final SupportWorld world = new SupportWorld();

    @BeforeEach
    void theJobHasStarted() {
        world.theSaturdayJobIsRequested();
        world.clockMovesTo(SATURDAY_10_10);
    }

    private FileReportResponse theProviderReportsTheCustomerWasNotHome() {
        String photo = world.uploadsAPhoto(PROVIDER, RESERVATION);
        return world.fileReport.file(new FileReportRequest(
                PROVIDER, RESERVATION, "CUSTOMER_NO_SHOW", "Nobody answered", photo, 2.9, 101.7));
    }

    @Test
    @Tag("REPORT-5")
    @Tag("REPORT-6")
    void supportConfirmingAProviderNoShowPublishesIt() {
        FileReportResponse filed = world.theCustomerReportsTheProviderDidNotCome();

        ConfirmNoShowResponse confirmed = world.confirmNoShow.confirm(new ConfirmNoShowRequest(filed.reportId()));

        assertThat(confirmed.noShow()).isEqualTo("PROVIDER");
        assertThat(confirmed.reservationId()).isEqualTo(RESERVATION);
        assertThat(world.publisher.published(NoShowConfirmedIE.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.reservationId()).isEqualTo(RESERVATION);
                    assertThat(event.noShow()).isEqualTo("PROVIDER");
                    assertThat(event.occurredAt()).isEqualTo(SATURDAY_10_10);
                });
        assertThat(world.publisher.published(ReportResolvedIE.class))
                .singleElement()
                .satisfies(event -> assertThat(event.reportId()).isEqualTo(filed.reportId()));
        assertThat(world.reports.find(new ReportId(filed.reportId())).orElseThrow().status())
                .isEqualTo(ReportStatus.RESOLVED);
        assertThat(world.incidents.of(new ProviderId(PROVIDER_ID)))
                .extracting(ProviderIncidents.Incident::kind)
                .containsExactly(ProviderIncidents.Kind.NO_SHOW);
    }

    @Test
    @Tag("REPORT-8")
    void supportConfirmingACustomerNoShowPublishesItWithoutCountingAgainstTheProvider() {
        FileReportResponse filed = theProviderReportsTheCustomerWasNotHome();

        ConfirmNoShowResponse confirmed = world.confirmNoShow.confirm(new ConfirmNoShowRequest(filed.reportId()));

        assertThat(confirmed.noShow()).isEqualTo("CUSTOMER");
        assertThat(world.publisher.published(NoShowConfirmedIE.class))
                .singleElement()
                .satisfies(event -> assertThat(event.noShow()).isEqualTo("CUSTOMER"));
        assertThat(world.incidents.of(new ProviderId(PROVIDER_ID))).isEmpty();
    }

    @Test
    @Tag("REPORT-5")
    void aNoShowIsConfirmedOnceAndOnlyForAReportThatExists() {
        FileReportResponse filed = world.theCustomerReportsTheProviderDidNotCome();
        world.confirmNoShow.confirm(new ConfirmNoShowRequest(filed.reportId()));

        assertThatThrownBy(() -> world.confirmNoShow.confirm(new ConfirmNoShowRequest(filed.reportId())))
                .isInstanceOf(SupportRuleViolation.class);
        assertThatThrownBy(() -> world.confirmNoShow.confirm(new ConfirmNoShowRequest("report-9")))
                .isInstanceOf(ReportNotFound.class);
        assertThat(world.publisher.published(NoShowConfirmedIE.class)).hasSize(1);
        assertThat(world.incidents.of(new ProviderId(PROVIDER_ID))).hasSize(1);
    }

    @Test
    @Tag("REPORT-5")
    void aNoShowCannotBeConfirmedForAReservationHomaDoesNotKnow() {
        FileReportResponse filed = world.theCustomerReportsTheProviderDidNotCome();
        world.facts.forget(new ReservationId(RESERVATION));

        assertThatThrownBy(() -> world.confirmNoShow.confirm(new ConfirmNoShowRequest(filed.reportId())))
                .isInstanceOf(ReservationNotFound.class);
        assertThat(world.publisher.published(NoShowConfirmedIE.class)).isEmpty();
    }

    @Test
    @Tag("REPORT-9")
    void resolvingAnOtherReportMovesNoMoney() {
        FileReportResponse filed = world.fileReport.file(
                new FileReportRequest(CUSTOMER, RESERVATION, "OTHER", "The helpers left a mess", null, null, null));

        var resolved = world.resolveReport.resolve(new ResolveReportRequest(filed.reportId(), "Helped both sides agree"));

        assertThat(resolved.status()).isEqualTo("RESOLVED");
        assertThat(world.publisher.published())
                .hasSize(2)
                .hasOnlyElementsOfTypes(ReportOpenedIE.class, ReportResolvedIE.class);
        assertThat(world.publisher.published(ReportResolvedIE.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.reportId()).isEqualTo(filed.reportId());
                    assertThat(event.reservationId()).isEqualTo(RESERVATION);
                    assertThat(event.occurredAt()).isEqualTo(SATURDAY_10_10);
                });
        assertThat(world.publisher.published(NoShowConfirmedIE.class)).isEmpty();
        assertThat(world.reports.find(new ReportId(filed.reportId())).orElseThrow().resolution())
                .contains("Helped both sides agree");
    }

    @Test
    @Tag("REPORT-9")
    void aReportThatDoesNotExistCannotBeResolvedAndOneResolvedIsNotResolvedAgain() {
        FileReportResponse filed = world.fileReport.file(
                new FileReportRequest(CUSTOMER, RESERVATION, "OTHER", "A mess", null, null, null));
        world.resolveReport.resolve(new ResolveReportRequest(filed.reportId(), "Settled"));

        assertThatThrownBy(() -> world.resolveReport.resolve(new ResolveReportRequest("report-9", "Settled")))
                .isInstanceOf(ReportNotFound.class);
        assertThatThrownBy(() -> world.resolveReport.resolve(new ResolveReportRequest(filed.reportId(), "Again")))
                .isInstanceOf(SupportRuleViolation.class);
        assertThat(world.publisher.published(ReportResolvedIE.class)).hasSize(1);
    }
}
