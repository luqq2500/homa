package com.homa.reservation.usecase.dto;

public record ProviderSearchResponse(java.util.List<ProviderSearchResponse.Provider> providers) {

    public record Provider(String providerId, com.homa.kernel.Money hourlyRate, com.homa.kernel.Money travelFee, com.homa.kernel.Money total, String acceptancePolicy) {}
}
