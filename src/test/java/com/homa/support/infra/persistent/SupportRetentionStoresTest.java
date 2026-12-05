package com.homa.support.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.support.domain.CustomerId;
import com.homa.support.domain.Evidence;
import com.homa.support.domain.Party;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReportCategory;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What Support keeps in Postgres once its reports and reservations are cleared. */
class SupportRetentionStoresTest {

    private static final Instant SATURDAY_10_10 = Instant.parse("2026-12-12T02:10:00Z");
    private static final Instant TWELVE_MONTHS_LATER = Instant.parse("2027-12-13T06:00:00Z");

    private final JdbcClient jdbc = JdbcClient.create(PostgresTestDatabase.freshMigratedSchema());
    private final JdbcReports reports = new JdbcReports(jdbc);
    private final JdbcReservationFacts reservations = new JdbcReservationFacts(jdbc);

    private ReservationFacts theReservation() {
        return new ReservationFacts(
                new ReservationId("reservation-1"),
                new CustomerId("customer-1"),
                "GOOGLE:google-customer",
                new com.homa.support.domain.ProviderId("provider-1"),
                "GOOGLE:google-provider",
                Instant.parse("2026-12-12T02:00:00Z"),
                Instant.parse("2026-12-13T06:00:00Z"),
                false);
    }

    private Report resolvedReportWithAnAnswer() {
        reservations.save(theReservation());
        Report report = Report.file(
                theReservation(),
                Party.CUSTOMER,
                ReportCategory.PROPERTY_DAMAGE,
                "A vase was broken",
                Optional.of(Evidence.photo("photos/vase")),
                SATURDAY_10_10);
        reports.save(report);
        Report stored = reports.find(report.id()).orElseThrow();
        stored.answer(Party.PROVIDER, "It was already cracked", Optional.of(Evidence.photo("photos/crack")), SATURDAY_10_10);
        stored.resolve("Settled", SATURDAY_10_10);
        reports.save(stored);
        return reports.find(report.id()).orElseThrow();
    }

    @Test
    void aClearedReportKeepsItsCategoryAndResolutionAndLosesItsWordsAndPhotos() {
        Report report = resolvedReportWithAnAnswer();
        assertThat(report.anonymise(TWELVE_MONTHS_LATER, reservations.find(report.reservationId()).orElseThrow()
                        .personalDataExpiresAt()))
                .isTrue();

        reports.save(report);

        Report stored = reports.find(report.id()).orElseThrow();
        assertThat(stored.description()).isEqualTo(Report.REMOVED);
        assertThat(stored.media()).isEmpty();
        assertThat(stored.answers()).singleElement().satisfies(answer -> {
            assertThat(answer.text()).isEqualTo(Report.REMOVED);
            assertThat(answer.evidence()).isEmpty();
        });
        assertThat(stored.category()).isEqualTo(ReportCategory.PROPERTY_DAMAGE);
        assertThat(stored.resolution()).contains("Settled");
    }

    @Test
    void theResolvedReportsStillHoldingWordsAreFoundByWhenTheyWereFiled() {
        Report report = resolvedReportWithAnAnswer();

        assertThat(reports.findResolvedHoldingContentFiledBy(SATURDAY_10_10.minusSeconds(1))).isEmpty();
        assertThat(reports.findResolvedHoldingContentFiledBy(SATURDAY_10_10)).hasSize(1);

        report.anonymiseForDeletedCustomer();
        reports.save(report);

        assertThat(reports.findResolvedHoldingContentFiledBy(SATURDAY_10_10)).isEmpty();
    }

    @Test
    void anOpenReportIsNeverFoundAsReadyToClear() {
        reservations.save(theReservation());
        reports.save(Report.file(
                theReservation(), Party.CUSTOMER, ReportCategory.OTHER, "Something else", Optional.empty(), SATURDAY_10_10));

        assertThat(reports.findResolvedHoldingContentFiledBy(TWELVE_MONTHS_LATER)).isEmpty();
    }

    @Test
    void theReportsAboutAReservationAreFoundByReservation() {
        Report report = resolvedReportWithAnAnswer();

        assertThat(reports.findAbout(report.reservationId())).extracting(Report::id).containsExactly(report.id());
        assertThat(reports.findAbout(new ReservationId("nobody"))).isEmpty();
    }

    @Test
    void aDeletedCustomersReservationsLoseTheirAccountAndOthersKeepIt() {
        reservations.save(theReservation());

        assertThat(reservations.findOfCustomer(new CustomerId("customer-1"))).hasSize(1);
        assertThat(reservations.findOfCustomer(new CustomerId("customer-2"))).isEmpty();

        reservations.save(theReservation().withDeletedCustomer());

        assertThat(reservations.find(new ReservationId("reservation-1")).orElseThrow().customerAccount())
                .isEqualTo(ReservationFacts.ERASED_ACCOUNT);
        assertThat(reservations.find(new ReservationId("reservation-1")).orElseThrow().providerAccount())
                .isEqualTo("GOOGLE:google-provider");
    }
}
