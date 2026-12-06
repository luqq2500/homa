package com.homa.support.usecase.dto;

public record CaseViewResponse(String caseId, String type, String status, java.time.Instant openedAt, String outcome, String closingNote, CaseViewResponse.Reservation reservation, CaseViewResponse.Customer customer, String providerId, CaseViewResponse.Report report) {

    public record Reservation(
            String reservationId,
            java.time.Instant jobStart,
            java.time.Instant jobEnd,
            String status,
            String cause,
            com.homa.kernel.Money refundToCustomer,
            com.homa.kernel.Money earnedByProvider,
            java.util.List<String> completionMedia) {}

    public record Customer(String customerId, String name, String phone, String address, String city, String arrivalNote) {}

    public record Report(
            String reportId,
            String filedBy,
            String category,
            String description,
            java.util.List<String> media,
            java.util.List<Answer> answers) {}

    public record Answer(String by, String text, java.util.List<String> media, java.time.Instant answeredAt) {}
}
