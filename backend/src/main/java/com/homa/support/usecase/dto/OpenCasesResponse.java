package com.homa.support.usecase.dto;

public record OpenCasesResponse(java.util.List<OpenCasesResponse.Case> cases) {

    public record Case(String caseId, String type, String reservationId, java.time.Instant openedAt, long openForMinutes) {}
}
