package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ProviderSearchRequest;
import com.homa.reservation.usecase.dto.ProviderSearchResponse;

/** A customer searches providers by city, jobs and time, cheapest first (SRCH-1 to SRCH-4). The time is optional; when given, the start, the hours and the helpers all are. */
public interface ProviderSearcher {

    ProviderSearchResponse search(ProviderSearchRequest request);
}
