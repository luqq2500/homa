package com.homa.support.infra.transport.controller;

import com.homa.support.usecase.dto.AnswerReportRequest;
import com.homa.support.usecase.dto.AnswerReportResponse;
import com.homa.support.usecase.dto.FileReportRequest;
import com.homa.support.usecase.dto.FileReportResponse;
import com.homa.support.usecase.dto.RequestReportPhotoUploadRequest;
import com.homa.support.usecase.dto.RequestReportPhotoUploadResponse;
import com.homa.support.usecase.port.in.ReportAnswerer;
import com.homa.support.usecase.port.in.ReportFiler;
import com.homa.support.usecase.port.in.ReportPhotoUploader;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What a signed-in customer or provider does with reports: files one about a reservation, and answers one about them. */
@RestController
@RequestMapping
public class ReportController {

    public record ReportBody(String category, String description, String photo, Double latitude, Double longitude) {}

    public record PhotoUploadBody(String contentType, long sizeBytes) {}

    public record AnswerBody(String text, String photo, Double latitude, Double longitude) {}

    private final ReportFiler filer;
    private final ReportAnswerer answerer;
    private final ReportPhotoUploader uploader;

    public ReportController(ReportFiler filer, ReportAnswerer answerer, ReportPhotoUploader uploader) {
        this.filer = filer;
        this.answerer = answerer;
        this.uploader = uploader;
    }

    @PostMapping("/reservations/{reservationId}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public FileReportResponse file(
            SignedInUser user, @PathVariable("reservationId") String reservationId, @RequestBody ReportBody body) {
        return filer.file(new FileReportRequest(
                user.account(),
                reservationId,
                body.category(),
                body.description(),
                body.photo(),
                body.latitude(),
                body.longitude()));
    }

    @PostMapping("/reservations/{reservationId}/report-photos")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestReportPhotoUploadResponse requestPhotoUpload(
            SignedInUser user, @PathVariable("reservationId") String reservationId, @RequestBody PhotoUploadBody body) {
        return uploader.requestUpload(
                new RequestReportPhotoUploadRequest(user.account(), reservationId, body.contentType(), body.sizeBytes()));
    }

    @PostMapping("/reports/{reportId}/answers")
    @ResponseStatus(HttpStatus.CREATED)
    public AnswerReportResponse answer(
            SignedInUser user, @PathVariable("reportId") String reportId, @RequestBody AnswerBody body) {
        return answerer.answer(new AnswerReportRequest(
                user.account(), reportId, body.text(), body.photo(), body.latitude(), body.longitude()));
    }
}
