package com.homa.provider.usecase.dto;

public record ProviderPageResponse(String providerId, boolean reservable, java.util.Set<String> jobs, java.util.Set<String> tools, java.util.Set<String> cities, com.homa.kernel.Money hourlyRate, com.homa.kernel.Money travelFee, String acceptancePolicy, long minimumNoticeMinutes, int minimumHelpers, long minimumDurationMinutes, java.util.List<ProviderPageResponse.GalleryPhoto> gallery) {

    public record GalleryPhoto(String photoId, String url) {}
}
