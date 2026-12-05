package com.homa.feedback.usecase.port.in;

import com.homa.feedback.usecase.dto.RateHomaRequest;
import com.homa.feedback.usecase.dto.RateHomaResponse;

/** The customer or the provider of a Completed reservation rates Homa once (RATE-1). */
public interface HomaRater {

    RateHomaResponse rate(RateHomaRequest request);
}
