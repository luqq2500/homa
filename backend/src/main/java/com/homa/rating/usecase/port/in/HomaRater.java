package com.homa.rating.usecase.port.in;

import com.homa.rating.usecase.dto.HomaRatingRequest;
import com.homa.rating.usecase.dto.HomaRatingResponse;

/** The customer or the provider rates Homa once for a Completed reservation: 1 to 5 stars and an optional comment (RATE-1). The answer never shows the other side's rating (RATE-2). */
public interface HomaRater {

    HomaRatingResponse rate(HomaRatingRequest request);
}
