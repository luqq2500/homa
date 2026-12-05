package com.homa.support.usecase.dto;

/** {@code photo} and its location are optional. */
public record AnswerReportRequest(
        String account, String reportId, String text, String photo, Double latitude, Double longitude) {}
