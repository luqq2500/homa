package com.homa.support.usecase;

import static com.homa.testsupport.Exported.list;
import static com.homa.testsupport.Exported.map;
import static org.assertj.core.api.Assertions.assertThat;

import com.homa.support.usecase.dto.AnswerReportRequest;
import com.homa.support.usecase.dto.ExportPersonalDataRequest;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What Support tells Support staff when a customer asks for their personal data: their reservations and every report about them. */
class SupportExportReportDataTest {

    private final SupportWorld world = new SupportWorld();
    private final SupportExportReportData export = new SupportExportReportData(world.facts, world.reports, world.media);

    @Test
    void aReservationOfTheCustomerIsExportedWithItsReportsAndAnswers() {
        world.theSaturdayJobIsRequested();
        world.clockMovesTo(SupportWorld.SATURDAY_10_10);
        String reportId = world.theCustomerReportsTheProviderDidNotCome().reportId();
        String photo = world.uploadsAPhoto(SupportWorld.PROVIDER, SupportWorld.RESERVATION);
        world.answerReport.answer(new AnswerReportRequest(
                SupportWorld.PROVIDER, reportId, "We were at the door", photo, 2.9, 101.7));

        Map<String, Object> data = export.export(new ExportPersonalDataRequest("customer-1")).data();

        assertThat(data).containsOnlyKeys("reservations");
        Map<String, Object> reservation = list(data.get("reservations")).get(0);
        assertThat(list(data.get("reservations"))).hasSize(1);
        assertThat(reservation)
                .containsEntry("reservationId", SupportWorld.RESERVATION)
                .containsEntry("account", SupportWorld.CUSTOMER)
                .containsEntry("providerId", SupportWorld.PROVIDER_ID)
                .containsEntry("jobStart", SupportWorld.SATURDAY_10_00.toString());
        Map<String, Object> report = list(reservation.get("reports")).get(0);
        assertThat(list(reservation.get("reports"))).hasSize(1);
        assertThat(report)
                .containsEntry("reportId", reportId)
                .containsEntry("filer", "CUSTOMER")
                .containsEntry("category", "PROVIDER_NO_SHOW")
                .containsEntry("status", "OPEN")
                .containsEntry("description", "Nobody came")
                .containsEntry("photo", null)
                .containsEntry("resolution", null);
        Map<String, Object> answer = list(report.get("answers")).get(0);
        assertThat(list(report.get("answers"))).hasSize(1);
        assertThat(answer)
                .containsEntry("by", "PROVIDER")
                .containsEntry("text", "We were at the door")
                .containsEntry("photo", "https://files.example/view/" + photo)
                .containsEntry("at", world.clock.instant().toString());
    }

    @Test
    void aResolvedReportShowsItsResolution() {
        world.theSaturdayJobIsRequested();
        world.clockMovesTo(SupportWorld.SATURDAY_10_10);
        String reportId = world.theCustomerReportsTheProviderDidNotCome().reportId();
        world.resolveReport.resolve(new com.homa.support.usecase.dto.ResolveReportRequest(reportId, "Settled"));

        Map<String, Object> data = export.export(new ExportPersonalDataRequest("customer-1")).data();

        Map<String, Object> report =
                list(map(list(data.get("reservations")).get(0)).get("reports")).get(0);
        assertThat(report).containsEntry("status", "RESOLVED").containsEntry("resolution", "Settled");
    }

    @Test
    void aReservationWithoutReportsHasAnEmptyList() {
        world.theSaturdayJobIsRequested();

        Map<String, Object> data = export.export(new ExportPersonalDataRequest("customer-1")).data();

        assertThat(list(list(data.get("reservations")).get(0).get("reports"))).isEmpty();
    }

    @Test
    void anotherCustomersReservationsAreNotIncluded() {
        world.theSaturdayJobIsRequested();

        Map<String, Object> data = export.export(new ExportPersonalDataRequest("customer-9")).data();

        assertThat(list(data.get("reservations"))).isEmpty();
    }
}
