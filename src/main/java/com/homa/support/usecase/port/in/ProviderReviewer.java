package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.ReviewProviderRequest;
import com.homa.support.usecase.dto.ReviewProviderResponse;

/** Support sees a provider's cancellations and confirmed no-shows before it decides on a suspension (REPORT-10, HANDLE-2). */
public interface ProviderReviewer {

    ReviewProviderResponse review(ReviewProviderRequest request);
}
