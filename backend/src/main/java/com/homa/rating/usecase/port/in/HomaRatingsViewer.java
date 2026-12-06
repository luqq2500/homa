package com.homa.rating.usecase.port.in;

import com.homa.rating.usecase.dto.HomaRatingsRequest;
import com.homa.rating.usecase.dto.HomaRatingsResponse;

/** Homa reads the ratings; no one else does (RATE-2). Only a Support user can reach it (SUP-1). */
public interface HomaRatingsViewer {

    HomaRatingsResponse view(HomaRatingsRequest request);
}
