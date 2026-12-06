package com.homa.support.usecase.dto;

public record ReportFilingRequest(String reservationId, String filedBy, String filerId, String category, String description, java.util.List<String> mediaIds) {}
