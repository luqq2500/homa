package com.homa.feedback.usecase.port.in;

import com.homa.feedback.usecase.dto.HomaRatingsResponse;

/** Homa's staff read what customers and providers think of Homa. No one else can (RATE-2). */
public interface HomaRatingReader {

    HomaRatingsResponse read();
}
