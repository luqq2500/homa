package com.homa.support.usecase.dto;

public record ReportAnswerRequest(String reportId, String answeredBy, String answererId, String text, java.util.List<String> mediaIds) {}
