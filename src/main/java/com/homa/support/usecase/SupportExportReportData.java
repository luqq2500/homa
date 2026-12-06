package com.homa.support.usecase;

import com.homa.support.domain.Answer;
import com.homa.support.domain.CustomerId;
import com.homa.support.domain.Evidence;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.usecase.dto.ExportPersonalDataRequest;
import com.homa.support.usecase.dto.ExportPersonalDataResponse;
import com.homa.support.usecase.port.in.PersonalDataExporter;
import com.homa.support.usecase.port.out.MediaStore;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Support collects what Support holds about a customer: each of their reservations it knows, and every report about them. */
public final class SupportExportReportData implements PersonalDataExporter {

    private final ReservationFactsRepository reservations;
    private final ReportRepository reports;
    private final MediaStore media;

    public SupportExportReportData(
            ReservationFactsRepository reservations, ReportRepository reports, MediaStore media) {
        this.reservations = reservations;
        this.reports = reports;
        this.media = media;
    }

    @Override
    public ExportPersonalDataResponse export(ExportPersonalDataRequest request) {
        List<Map<String, Object>> held = new ArrayList<>();
        for (ReservationFacts reservation : reservations.findOfCustomer(new CustomerId(request.customerId()))) {
            Map<String, Object> described = new LinkedHashMap<>();
            described.put("reservationId", reservation.reservationId().value());
            described.put("account", reservation.customerAccount());
            described.put("providerId", reservation.providerId().value());
            described.put("jobStart", reservation.jobStart().toString());
            described.put("reports", reports.findAbout(reservation.reservationId()).stream().map(this::describe).toList());
            held.add(described);
        }
        return new ExportPersonalDataResponse(Map.of("reservations", held));
    }

    private Map<String, Object> describe(Report report) {
        Map<String, Object> described = new LinkedHashMap<>();
        described.put("reportId", report.id().value());
        described.put("filer", report.filer().name());
        described.put("category", report.category().name());
        described.put("status", report.status().name());
        described.put("description", report.description());
        described.put("photo", report.media().map(Evidence::photo).map(media::viewUrl).orElse(null));
        described.put("resolution", report.resolution().orElse(null));
        described.put("answers", report.answers().stream().map(this::describe).toList());
        return described;
    }

    private Map<String, Object> describe(Answer answer) {
        Map<String, Object> described = new LinkedHashMap<>();
        described.put("by", answer.by().name());
        described.put("text", answer.text());
        described.put("photo", answer.evidence().map(Evidence::photo).map(media::viewUrl).orElse(null));
        described.put("at", answer.at().toString());
        return described;
    }
}
