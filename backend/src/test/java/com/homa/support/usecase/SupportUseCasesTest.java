package com.homa.support.usecase;

import static com.homa.support.usecase.SupportWorld.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CustomerDataRequestedIE;
import com.homa.ie.events.CustomerDeletedIE;
import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.ie.events.ProviderSuspensionLiftedIE;
import com.homa.ie.events.RefundFailedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.ie.events.TransferFailedIE;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.support.domain.Report;
import com.homa.support.domain.SupportCase;
import com.homa.support.domain.exception.RuleViolation;
import com.homa.support.usecase.dto.CaseCloseRequest;
import com.homa.support.usecase.dto.CaseViewRequest;
import com.homa.support.usecase.dto.OpenCasesRequest;
import com.homa.support.usecase.dto.ProviderSuspensionRequest;
import com.homa.support.usecase.dto.ReportAnswerRequest;
import com.homa.support.usecase.dto.ReportFilingRequest;
import com.homa.support.usecase.dto.ReportResolutionRequest;
import com.homa.support.usecase.dto.SuspendedProvidersRequest;
import com.homa.support.usecase.dto.SuspensionLiftRequest;
import com.homa.support.usecase.dto.SupportSignInRequest;
import com.homa.support.usecase.exception.CaseNotFound;
import com.homa.support.usecase.exception.NotAllowListed;
import com.homa.support.usecase.exception.NotInThisReservation;
import com.homa.support.usecase.exception.ReportNotFound;
import com.homa.support.usecase.exception.ReservationUnknown;
import com.homa.support.usecase.exception.SuspensionNotFound;
import com.homa.support.usecase.ie.HandleCustomerDataRequestedIE;
import com.homa.support.usecase.ie.HandleCustomerDeletedIE;
import com.homa.support.usecase.ie.HandleCustomerProfileChangedIE;
import com.homa.support.usecase.ie.HandleRefundFailedIE;
import com.homa.support.usecase.ie.HandleReservationCompletedIE;
import com.homa.support.usecase.ie.HandleReservationEndedIE;
import com.homa.support.usecase.ie.HandleReservationRequestedIE;
import com.homa.support.usecase.ie.HandleTransferFailedIE;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class SupportUseCasesTest {

    private final SupportWorld world = new SupportWorld();

    private FileReport reportFiler() {
        return new FileReport(world.reservationRepository, world.reportRepository, world.liveMediaStore, world.caseOpener, world.notifier, world.publisher, world.clock);
    }

    private ResolveReport resolver() {
        return new ResolveReport(world.reportRepository, world.caseRepository, world.notifier, world.publisher, world.clock);
    }

    private SuspendProvider suspender() {
        return new SuspendProvider(world.reportRepository, world.suspensionRepository, world.notifier, world.publisher, world.clock);
    }

    private ReportFilingRequest aisyahReports(String category, String description) {
        return new ReportFilingRequest("res-1", "CUSTOMER", "aisyah", category, description, List.of());
    }

    // ---- sign-in (SUP-1) ----------------------------------------------------------------------------------------------

    @Test
    @Tag("SUP-1")
    void onlyAllowListedSupportUsersSignIn() {
        // Support signs in with homa.helpsupport@gmail.com. Azman's account can't open the console.
        SignInSupport signIn = new SignInSupport(world.users);

        assertThat(signIn.signIn(new SupportSignInRequest("homa.helpsupport@gmail.com")).email()).isEqualTo("homa.helpsupport@gmail.com");
        assertThatThrownBy(() -> signIn.signIn(new SupportSignInRequest("azman@example.test"))).isInstanceOf(NotAllowListed.class);
    }

    // ---- reports (RPT-1, SUP-2) -----------------------------------------------------------------------------------------

    @Test
    @Tag("RPT-1")
    @Tag("SUP-2")
    void filedReportOpensCaseAndTellsOtherSide() {
        // Aisyah reports a Provider No Show at 10:10. A case opens, and an email arrives.
        var response = reportFiler().file(aisyahReports("PROVIDER_NO_SHOW", "Nobody came"));

        Report report = world.reports.get(response.reportId());
        assertThat(report.filedBy()).isEqualTo(Report.Side.CUSTOMER);
        assertThat(report.category()).isEqualTo(Report.Category.PROVIDER_NO_SHOW);
        assertThat(report.filedAt()).isEqualTo(at(12, 10, 10));
        SupportCase supportCase = world.cases.get(response.caseId());
        assertThat(supportCase.type()).isEqualTo(SupportCase.Type.REPORT);
        assertThat(supportCase.reservationId()).isEqualTo("res-1");
        assertThat(supportCase.subjectId()).isEqualTo(report.id());
        assertThat(world.emails).containsExactly("REPORT " + response.caseId());
        assertThat(world.notices).containsExactly("other side told of report " + report.id() + " (PROVIDER)");
        ReportOpenedIE opened = world.onlyPublished(ReportOpenedIE.class);
        assertThat(opened.reportId()).isEqualTo(report.id());
        assertThat(opened.reservationId()).isEqualTo("res-1");
        assertThat(opened.filedBy()).isEqualTo("CUSTOMER");
        assertThat(opened.category()).isEqualTo("PROVIDER_NO_SHOW");
    }

    @Test
    @Tag("RPT-9")
    void aProvidersCustomerNoShowReportWithLiveMediaIsFiled() {
        world.liveMedia.add("door-photo");

        var response = reportFiler().file(new ReportFilingRequest("res-1", "PROVIDER", "kemas-home", "CUSTOMER_NO_SHOW", "No one answered", List.of("door-photo")));

        assertThat(world.reports.get(response.reportId()).media()).containsExactly("door-photo");
        assertThat(world.notices).containsExactly("other side told of report " + response.reportId() + " (CUSTOMER)");
        assertThatThrownBy(() -> reportFiler().file(new ReportFilingRequest("res-1", "PROVIDER", "kemas-home", "CUSTOMER_NO_SHOW", "x", List.of("library-photo"))))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("RPT-9"));
    }

    @Test
    @Tag("RPT-1")
    void aReportThatBreaksARuleOpensNoCaseAndSendsNoEmail() {
        world.now = at(13, 14, 0);

        assertThatThrownBy(() -> reportFiler().file(aisyahReports("OTHER", "Too late"))).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("RPT-1"));

        assertThat(world.reports).isEmpty();
        assertThat(world.cases).isEmpty();
        assertThat(world.emails).isEmpty();
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("RPT-1")
    void onlyTheCustomerOrTheProviderOfTheReservationReportsIt() {
        assertThatThrownBy(() -> reportFiler().file(new ReportFilingRequest("res-1", "CUSTOMER", "mei", "OTHER", "x", List.of()))).isInstanceOf(NotInThisReservation.class);
        assertThatThrownBy(() -> reportFiler().file(new ReportFilingRequest("res-1", "PROVIDER", "aisyah", "OTHER", "x", List.of()))).isInstanceOf(NotInThisReservation.class);
        assertThatThrownBy(() -> reportFiler().file(new ReportFilingRequest("unknown", "CUSTOMER", "aisyah", "OTHER", "x", List.of()))).isInstanceOf(ReservationUnknown.class);
        assertThat(world.reports).isEmpty();
    }

    @Test
    @Tag("RPT-5")
    void otherSideAnswersOpenReport() {
        String reportId = reportFiler().file(aisyahReports("PROVIDER_NO_SHOW", "Nobody came")).reportId();
        world.now = at(12, 10, 30);
        world.liveMedia.add("door-photo");

        var answered = new AnswerReport(world.reportRepository, world.liveMediaStore, world.clock)
                .answer(new ReportAnswerRequest(reportId, "PROVIDER", "kemas-home", "We were there at 9:55", List.of("door-photo")));

        assertThat(answered.answers()).isEqualTo(1);
        assertThat(world.reports.get(reportId).answers()).singleElement().satisfies(a -> assertThat(a.answeredAt()).isEqualTo(at(12, 10, 30)));
        assertThatThrownBy(() -> new AnswerReport(world.reportRepository, world.liveMediaStore, world.clock)
                        .answer(new ReportAnswerRequest(reportId, "PROVIDER", "aisyah", "x", List.of()))).isInstanceOf(NotInThisReservation.class);
        assertThatThrownBy(() -> new AnswerReport(world.reportRepository, world.liveMediaStore, world.clock)
                        .answer(new ReportAnswerRequest(reportId, "PROVIDER", "kemas-home", "x", List.of("library-photo")))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> new AnswerReport(world.reportRepository, world.liveMediaStore, world.clock)
                        .answer(new ReportAnswerRequest("unknown", "PROVIDER", "kemas-home", "x", List.of()))).isInstanceOf(ReportNotFound.class);
    }

    // ---- cases (SUP-2, SUP-3, SUP-4) --------------------------------------------------------------------------------------

    @Test
    @Tag("SUP-2")
    void everyCaseIsEmailedToSupport() {
        // A report, a failed refund, a failed transfer and a data request each open a case and an email.
        reportFiler().file(aisyahReports("OTHER", "x"));
        new HandleRefundFailedIE(world.caseOpener).handle(new RefundFailedIE(UUID.randomUUID(), at(12, 11, 0), "refund-1", "res-1", "aisyah", Money.ofSen(17000)));
        new HandleTransferFailedIE(world.caseOpener).handle(new TransferFailedIE(UUID.randomUUID(), at(14, 9, 0), "payout-1", "res-1", "kemas-home", Money.ofSen(18590)));
        new HandleCustomerDataRequestedIE(world.caseOpener).handle(new CustomerDataRequestedIE(UUID.randomUUID(), at(7, 9, 0), "aisyah"));

        assertThat(world.cases.values()).extracting(SupportCase::type)
                .containsExactly(SupportCase.Type.REPORT, SupportCase.Type.REFUND_FAILED, SupportCase.Type.TRANSFER_FAILED, SupportCase.Type.DATA_REQUEST);
        assertThat(world.emails).hasSize(4);
        assertThat(world.cases.values()).extracting(SupportCase::subjectId).contains("refund-1", "payout-1", "aisyah");
        assertThat(world.cases.values().stream().filter(c -> c.type() == SupportCase.Type.DATA_REQUEST).findFirst().orElseThrow().reservationId()).isNull();
    }

    @Test
    @Tag("CNL-9")
    void opensFailedRefundCase() {
        new HandleRefundFailedIE(world.caseOpener).handle(new RefundFailedIE(UUID.randomUUID(), at(11, 22, 1), "refund-1", "res-1", "aisyah", Money.ofSen(17000)));

        assertThat(world.cases.values()).singleElement().satisfies(c -> {
            assertThat(c.type()).isEqualTo(SupportCase.Type.REFUND_FAILED);
            assertThat(c.reservationId()).isEqualTo("res-1");
            assertThat(c.subjectId()).isEqualTo("refund-1");
        });
        assertThat(world.emails).hasSize(1);
    }

    @Test
    @Tag("RES-27")
    void opensFailedTransferCase() {
        new HandleTransferFailedIE(world.caseOpener).handle(new TransferFailedIE(UUID.randomUUID(), at(14, 9, 0), "payout-1", "res-1", "kemas-home", Money.ofSen(18590)));

        assertThat(world.cases.values()).singleElement().satisfies(c -> {
            assertThat(c.type()).isEqualTo(SupportCase.Type.TRANSFER_FAILED);
            assertThat(c.reservationId()).isEqualTo("res-1");
            assertThat(c.subjectId()).isEqualTo("payout-1");
        });
        assertThat(world.emails).hasSize(1);
    }

    @Test
    @Tag("CUS-6")
    void opensDataRequestCase() {
        // Aisyah taps Request my data on Monday: a case opens, and Support sends her data the following Monday.
        new HandleCustomerDataRequestedIE(world.caseOpener).handle(new CustomerDataRequestedIE(UUID.randomUUID(), at(7, 9, 0), "aisyah"));

        assertThat(world.cases.values()).singleElement().satisfies(c -> {
            assertThat(c.type()).isEqualTo(SupportCase.Type.DATA_REQUEST);
            assertThat(c.subjectId()).isEqualTo("aisyah");
            assertThat(c.reservationId()).isNull();
        });
        assertThat(world.emails).hasSize(1);
    }

    @Test
    @Tag("SUP-3")
    void listsOldestFirstWithTypeReservationAndAge() {
        // Aisyah's 10:10 report is above a refund that failed at 11:00.
        world.now = at(12, 11, 0);
        new HandleRefundFailedIE(world.caseOpener).handle(new RefundFailedIE(UUID.randomUUID(), world.now, "refund-1", "res-1", "aisyah", Money.ofSen(17000)));
        world.now = at(12, 10, 10);
        reportFiler().file(aisyahReports("PROVIDER_NO_SHOW", "Nobody came"));
        world.now = at(12, 12, 40);

        var open = new ViewOpenCases(world.caseRepository, world.clock).view(new OpenCasesRequest());

        assertThat(open.cases()).extracting(c -> c.type()).containsExactly("REPORT", "REFUND_FAILED");
        assertThat(open.cases().get(0).reservationId()).isEqualTo("res-1");
        assertThat(open.cases().get(0).openForMinutes()).isEqualTo(150);
        assertThat(open.cases().get(1).openForMinutes()).isEqualTo(100);
        assertThat(open.cases().get(0).openedAt()).isEqualTo(at(12, 10, 10));
    }

    @Test
    @Tag("SUP-3")
    void aClosedCaseIsNotListed() {
        var response = reportFiler().file(aisyahReports("OTHER", "x"));
        resolver().resolve(new ReportResolutionRequest(response.reportId(), "RESOLVED"));
        new CloseCase(world.caseRepository, world.notifier, world.clock).close(new CaseCloseRequest(response.caseId(), "Settled"));

        assertThat(new ViewOpenCases(world.caseRepository, world.clock).view(new OpenCasesRequest()).cases()).isEmpty();
    }

    @Test
    @Tag("SUP-4")
    @Tag("RES-22")
    void showsReservationBothSidesMediaReportAndPayments() {
        // Support reads the case and sees Kemas Home has no live media from 10:00.
        var filed = reportFiler().file(new ReportFilingRequest("res-1", "CUSTOMER", "aisyah", "PROVIDER_NO_SHOW", "Nobody came", List.of("vase-photo")));
        world.liveMedia.add("door-photo");
        new AnswerReport(world.reportRepository, world.liveMediaStore, world.clock)
                .answer(new ReportAnswerRequest(filed.reportId(), "PROVIDER", "kemas-home", "We came", List.of("door-photo")));
        world.reservations.put("res-1", world.reservations.get("res-1").completed(List.of("kitchen-photo")));

        var view = new ViewCase(world.caseRepository, world.reservationRepository, world.customerContacts, world.reportRepository).view(new CaseViewRequest(filed.caseId()));

        assertThat(view.type()).isEqualTo("REPORT");
        assertThat(view.status()).isEqualTo("OPEN");
        assertThat(view.providerId()).isEqualTo("kemas-home");
        assertThat(view.reservation().reservationId()).isEqualTo("res-1");
        assertThat(view.reservation().jobStart()).isEqualTo(at(12, 10, 0));
        assertThat(view.reservation().jobEnd()).isEqualTo(at(12, 14, 0));
        assertThat(view.reservation().status()).isEqualTo("COMPLETED");
        assertThat(view.reservation().completionMedia()).containsExactly("kitchen-photo");
        assertThat(view.customer().name()).isEqualTo("Aisyah");
        assertThat(view.customer().phone()).isEqualTo("012-345 6789");
        assertThat(view.customer().address()).isEqualTo("12 Jalan Salak, Salak Tinggi");
        assertThat(view.customer().arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
        assertThat(view.report().category()).isEqualTo("PROVIDER_NO_SHOW");
        assertThat(view.report().filedBy()).isEqualTo("CUSTOMER");
        assertThat(view.report().description()).isEqualTo("Nobody came");
        assertThat(view.report().media()).containsExactly("vase-photo");
        assertThat(view.report().answers()).singleElement().satisfies(a -> {
            assertThat(a.by()).isEqualTo("PROVIDER");
            assertThat(a.media()).containsExactly("door-photo");
        });
    }

    @Test
    @Tag("SUP-4")
    void aFailedRefundCaseShowsWhatHappenedToTheMoney() {
        world.reservations.put("res-1", world.reservations.get("res-1").ended("CANCELLED", "CANCELLED_BY_CUSTOMER", Money.ofSen(17000), Money.ofSen(5000)));
        new HandleRefundFailedIE(world.caseOpener).handle(new RefundFailedIE(UUID.randomUUID(), at(11, 22, 1), "refund-1", "res-1", "aisyah", Money.ofSen(17000)));
        String caseId = world.cases.keySet().iterator().next();

        var view = new ViewCase(world.caseRepository, world.reservationRepository, world.customerContacts, world.reportRepository).view(new CaseViewRequest(caseId));

        assertThat(view.type()).isEqualTo("REFUND_FAILED");
        assertThat(view.report()).isNull();
        assertThat(view.reservation().refundToCustomer()).isEqualTo(Money.ofSen(17000));
        assertThat(view.reservation().earnedByProvider()).isEqualTo(Money.ofSen(5000));
        assertThat(view.reservation().cause()).isEqualTo("CANCELLED_BY_CUSTOMER");
        assertThat(view.customer().customerId()).isEqualTo("aisyah");
    }

    @Test
    @Tag("SUP-4")
    void aClosedCaseShowsItsNoteAndOnlyAReportCaseLooksUpAReport() {
        new HandleRefundFailedIE(world.caseOpener).handle(new RefundFailedIE(UUID.randomUUID(), at(11, 22, 1), "refund-1", "res-1", "aisyah", Money.ofSen(17000)));
        String caseId = world.cases.keySet().iterator().next();
        new CloseCase(world.caseRepository, world.notifier, world.clock).close(new CaseCloseRequest(caseId, "Sent the RM170 by hand"));

        var view = new ViewCase(world.caseRepository, world.reservationRepository, world.customerContacts, world.reportRepository).view(new CaseViewRequest(caseId));

        assertThat(view.status()).isEqualTo("CLOSED");
        assertThat(view.closingNote()).isEqualTo("Sent the RM170 by hand");
        assertThat(world.reportLookups).as("a refund case has no report to look up").isZero();
    }

    @Test
    @Tag("SUP-4")
    void aDataRequestCaseHasNoReservationToShow() {
        new HandleCustomerDataRequestedIE(world.caseOpener).handle(new CustomerDataRequestedIE(UUID.randomUUID(), at(7, 9, 0), "aisyah"));
        String caseId = world.cases.keySet().iterator().next();
        var viewer = new ViewCase(world.caseRepository, world.reservationRepository, world.customerContacts, world.reportRepository);

        var view = viewer.view(new CaseViewRequest(caseId));

        assertThat(view.reservation()).isNull();
        assertThat(view.customer()).isNull();
        assertThat(view.providerId()).isNull();
        assertThatThrownBy(() -> viewer.view(new CaseViewRequest("unknown"))).isInstanceOf(CaseNotFound.class);
    }

    // ---- resolving and closing (SUP-5, SUP-7, RPT-11) ------------------------------------------------------------------

    @Test
    @Tag("SUP-5")
    void publishesReportResolvedWithOutcome() {
        // Support confirms the Provider No Show, and Homa refunds Aisyah RM220.
        var filed = reportFiler().file(aisyahReports("PROVIDER_NO_SHOW", "Nobody came"));
        world.now = at(12, 11, 0);

        var resolved = resolver().resolve(new ReportResolutionRequest(filed.reportId(), "NO_SHOW_CONFIRMED"));

        assertThat(resolved.outcomeCode()).isEqualTo("PROVIDER_NO_SHOW_CONFIRMED");
        assertThat(resolved.caseId()).isEqualTo(filed.caseId());
        ReportResolvedIE event = world.onlyPublished(ReportResolvedIE.class);
        assertThat(event.reportId()).isEqualTo(filed.reportId());
        assertThat(event.reservationId()).isEqualTo("res-1");
        assertThat(event.outcome()).isEqualTo("PROVIDER_NO_SHOW_CONFIRMED");
        assertThat(world.cases.get(filed.caseId()).outcome()).isEqualTo("PROVIDER_NO_SHOW_CONFIRMED");
        assertThat(world.cases.get(filed.caseId()).isClosed()).isFalse();
        assertThat(world.notices.stream().filter(n -> n.startsWith("both told report resolved"))).as("Reservation tells both, with the refund").isEmpty();
    }

    @Test
    @Tag("SUP-5")
    void aReportWithoutItsCaseCannotBeResolved() {
        String reportId = reportFiler().file(aisyahReports("OTHER", "x")).reportId();
        world.cases.clear();

        assertThatThrownBy(() -> resolver().resolve(new ReportResolutionRequest(reportId, "RESOLVED"))).isInstanceOf(CaseNotFound.class);

        assertThat(world.reports.get(reportId).isOpen()).isTrue();
        assertThat(world.events.stream().filter(ReportResolvedIE.class::isInstance)).isEmpty();
    }

    @Test
    @Tag("RPT-5")
    void theCustomerAnswersAProvidersReport() {
        var filed = reportFiler().file(new ReportFilingRequest("res-1", "PROVIDER", "kemas-home", "PROPERTY_DAMAGE", "Aisyah's child broke our ladder", List.of()));
        AnswerReport answerer = new AnswerReport(world.reportRepository, world.liveMediaStore, world.clock);

        assertThat(answerer.answer(new ReportAnswerRequest(filed.reportId(), "CUSTOMER", "aisyah", "It was already broken", List.of())).answers()).isEqualTo(1);
        assertThatThrownBy(() -> answerer.answer(new ReportAnswerRequest(filed.reportId(), "CUSTOMER", "kemas-home", "x", List.of()))).isInstanceOf(NotInThisReservation.class);
    }

    @Test
    @Tag("RPT-11")
    void anOtherReportIsResolvedCaseByCaseAndBothSidesAreTold() {
        var filed = reportFiler().file(aisyahReports("PROPERTY_DAMAGE", "Vase cracked"));

        var resolved = resolver().resolve(new ReportResolutionRequest(filed.reportId(), "RESOLVED"));

        assertThat(resolved.outcomeCode()).isEqualTo("OTHER");
        assertThat(world.onlyPublished(ReportResolvedIE.class).outcome()).isEqualTo("OTHER");
        assertThat(world.notices).contains("both told report resolved " + filed.reportId());
    }

    @Test
    @Tag("RPT-12")
    void resolvedCustomerReportOffersSuspend() {
        var customers = reportFiler().file(aisyahReports("SAFETY_AND_MISCONDUCT", "Rude helper"));
        var providers = reportFiler().file(new ReportFilingRequest("res-1", "PROVIDER", "kemas-home", "OTHER", "She was rude", List.of()));

        assertThat(resolver().resolve(new ReportResolutionRequest(customers.reportId(), "RESOLVED")).suspendOffered()).isTrue();
        assertThat(resolver().resolve(new ReportResolutionRequest(providers.reportId(), "RESOLVED")).suspendOffered()).as("a provider's own report doesn't count").isFalse();
        assertThatThrownBy(() -> resolver().resolve(new ReportResolutionRequest("unknown", "RESOLVED"))).isInstanceOf(ReportNotFound.class);
        assertThatThrownBy(() -> resolver().resolve(new ReportResolutionRequest(customers.reportId(), "RESOLVED"))).isInstanceOf(RuleViolation.class);
    }

    @Test
    @Tag("SUP-7")
    void closingTellsBothSides() {
        // Support closes Aisyah's case: "No live media at 10:00; full refund."
        var filed = reportFiler().file(aisyahReports("PROVIDER_NO_SHOW", "Nobody came"));
        resolver().resolve(new ReportResolutionRequest(filed.reportId(), "NO_SHOW_CONFIRMED"));
        world.now = at(12, 12, 0);
        CloseCase closer = new CloseCase(world.caseRepository, world.notifier, world.clock);

        assertThatThrownBy(() -> closer.close(new CaseCloseRequest(filed.caseId(), " "))).isInstanceOf(RuleViolation.class);
        var closed = closer.close(new CaseCloseRequest(filed.caseId(), "No live media at 10:00; full refund."));

        assertThat(closed.caseId()).isEqualTo(filed.caseId());
        assertThat(world.cases.get(filed.caseId()).isClosed()).isTrue();
        assertThat(world.cases.get(filed.caseId()).closedAt()).isEqualTo(at(12, 12, 0));
        assertThat(world.notices).contains("both told case closed " + filed.caseId());
        assertThatThrownBy(() -> closer.close(new CaseCloseRequest(filed.caseId(), "Again"))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> closer.close(new CaseCloseRequest("unknown", "Note"))).isInstanceOf(CaseNotFound.class);
    }

    // ---- suspension (RPT-12, RPT-13, SUP-6) -----------------------------------------------------------------------------

    private String resolvedCustomerReport() {
        String reportId = reportFiler().file(aisyahReports("SAFETY_AND_MISCONDUCT", "Rude helper")).reportId();
        resolver().resolve(new ReportResolutionRequest(reportId, "RESOLVED"));
        world.events.clear();
        world.notices.clear();
        return reportId;
    }

    @Test
    @Tag("RPT-12")
    @Tag("RPT-13")
    @Tag("SUP-6")
    void publishesProviderSuspended() {
        // Support resolves the report and suspends Kemas Home.
        String reportId = resolvedCustomerReport();

        var response = suspender().suspend(new ProviderSuspensionRequest(reportId));

        assertThat(response.providerId()).isEqualTo("kemas-home");
        assertThat(world.suspensions.get(response.suspensionId()).isActive()).isTrue();
        ProviderSuspendedIE event = world.onlyPublished(ProviderSuspendedIE.class);
        assertThat(event.providerId()).isEqualTo("kemas-home");
        assertThat(event.reportId()).isEqualTo(reportId);
        assertThat(world.notices).containsExactly("provider told suspended kemas-home");
        assertThat(new ViewSuspendedProviders(world.suspensionRepository).view(new SuspendedProvidersRequest()).suspensions())
                .singleElement().satisfies(s -> {
                    assertThat(s.providerId()).isEqualTo("kemas-home");
                    assertThat(s.reportId()).isEqualTo(reportId);
                    assertThat(s.suspensionId()).isEqualTo(response.suspensionId());
                });
    }

    @Test
    @Tag("RPT-12")
    void aProviderIsSuspendedOnlyOnceAtATimeAndOnlyAfterTheReportIsResolved() {
        String openReport = reportFiler().file(aisyahReports("OTHER", "Still open")).reportId();
        assertThatThrownBy(() -> suspender().suspend(new ProviderSuspensionRequest(openReport))).isInstanceOf(RuleViolation.class);
        assertThatThrownBy(() -> suspender().suspend(new ProviderSuspensionRequest("unknown"))).isInstanceOf(ReportNotFound.class);
        assertThat(world.suspensions).isEmpty();

        resolver().resolve(new ReportResolutionRequest(openReport, "RESOLVED"));
        suspender().suspend(new ProviderSuspensionRequest(openReport));
        assertThatThrownBy(() -> suspender().suspend(new ProviderSuspensionRequest(openReport))).isInstanceOf(RuleViolation.class);
        assertThat(world.suspensions).hasSize(1);
    }

    @Test
    @Tag("RPT-12")
    @Tag("SUP-6")
    void publishesSuspensionLifted() {
        // Azman explains on Friday, Support lifts it, and Kemas Home shows in search again straight away.
        String reportId = resolvedCustomerReport();
        String suspensionId = suspender().suspend(new ProviderSuspensionRequest(reportId)).suspensionId();
        world.events.clear();
        world.now = at(14, 9, 0);

        var lifted = new LiftSuspension(world.suspensionRepository, world.publisher, world.clock).lift(new SuspensionLiftRequest(suspensionId));

        assertThat(lifted.providerId()).isEqualTo("kemas-home");
        assertThat(world.suspensions.get(suspensionId).isActive()).isFalse();
        ProviderSuspensionLiftedIE event = world.onlyPublished(ProviderSuspensionLiftedIE.class);
        assertThat(event.providerId()).isEqualTo("kemas-home");
        assertThat(event.occurredAt()).isEqualTo(at(14, 9, 0));
        assertThat(new ViewSuspendedProviders(world.suspensionRepository).view(new SuspendedProvidersRequest()).suspensions()).isEmpty();
        assertThatThrownBy(() -> new LiftSuspension(world.suspensionRepository, world.publisher, world.clock).lift(new SuspensionLiftRequest("unknown")))
                .isInstanceOf(SuspensionNotFound.class);
        assertThat(suspender().suspend(new ProviderSuspensionRequest(reportId)).suspensionId()).as("it can be suspended again after a new report").isNotNull();
    }

    // ---- what Support learns from other contexts ---------------------------------------------------------------------------

    @Test
    @Tag("SUP-4")
    void learnsOfReservationsTheirEndAndTheirCompletionMedia() {
        world.reservations.clear();
        new HandleReservationRequestedIE(world.reservationRepository).handle(new ReservationRequestedIE(UUID.randomUUID(), at(7, 20, 0), "res-9", "mei", "kemas-home",
                new TimeInterval(at(14, 8, 0), at(14, 10, 0)), at(15, 10, 0), false));
        new HandleReservationRequestedIE(world.reservationRepository).handle(new ReservationRequestedIE(UUID.randomUUID(), at(7, 20, 0), "res-9", "other", "other",
                new TimeInterval(at(14, 8, 0), at(14, 10, 0)), at(15, 10, 0), false));

        assertThat(world.reservations.get("res-9").customerId()).as("a repeated event changes nothing").isEqualTo("mei");
        assertThat(world.reservations.get("res-9").protectionWindowEnd()).isEqualTo(at(15, 10, 0));

        new HandleReservationCompletedIE(world.reservationRepository).handle(new ReservationCompletedIE(UUID.randomUUID(), at(14, 10, 0), "res-9", "mei", "kemas-home",
                Money.ofSen(5000), at(15, 10, 0), List.of("photo")));
        assertThat(world.reservations.get("res-9").completionMedia()).containsExactly("photo");

        new HandleReservationEndedIE(world.reservationRepository).handle(new ReservationEndedIE(UUID.randomUUID(), at(15, 9, 0), "res-9", "mei", "kemas-home",
                "CANCELLED", "PROVIDER_NO_SHOW", Money.ofSen(5000), Money.ofSen(0), false, new TimeInterval(at(14, 8, 0), at(14, 10, 0)), at(15, 10, 0)));
        assertThat(world.reservations.get("res-9").status()).isEqualTo("CANCELLED");
        assertThat(world.reservations.get("res-9").cause()).isEqualTo("PROVIDER_NO_SHOW");
        assertThat(world.reservations.get("res-9").refundToCustomer()).isEqualTo(Money.ofSen(5000));

        new HandleReservationEndedIE(world.reservationRepository).handle(new ReservationEndedIE(UUID.randomUUID(), at(15, 9, 0), "unknown", "x", "y", "CANCELLED", "X",
                Money.ofSen(1), Money.ofSen(0), false, new TimeInterval(at(14, 8, 0), at(14, 10, 0)), at(15, 10, 0)));
        new HandleReservationCompletedIE(world.reservationRepository).handle(new ReservationCompletedIE(UUID.randomUUID(), at(14, 10, 0), "unknown", "x", "y",
                Money.ofSen(5000), at(15, 10, 0), List.of()));
        assertThat(world.reservations).doesNotContainKey("unknown");
    }

    @Test
    @Tag("SUP-4")
    void keepsACustomersDetailsForCasesUntilTheyDeleteTheirAccount() {
        new HandleCustomerProfileChangedIE(world.customerContacts).handle(new CustomerProfileChangedIE(UUID.randomUUID(), at(10, 9, 0), "aisyah", "Aisyah", "012-345 6789",
                true, "5 Jalan Cyber", "Cyberjaya", "Gate 2"));

        assertThat(world.customers.get("aisyah").city()).isEqualTo("Cyberjaya");
        assertThat(world.customers.get("aisyah").arrivalNote()).isEqualTo("Gate 2");

        new HandleCustomerDeletedIE(world.customerContacts).handle(new CustomerDeletedIE(UUID.randomUUID(), at(11, 9, 0), "aisyah"));
        assertThat(world.customers).doesNotContainKey("aisyah");
    }
}
