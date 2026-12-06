package com.homa.support.usecase.dto;

public record SuspendedProvidersResponse(java.util.List<SuspendedProvidersResponse.Suspension> suspensions) {

    public record Suspension(String suspensionId, String providerId, String reportId, java.time.Instant suspendedAt) {}
}
