package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.OfferingsRequest;
import com.homa.provider.usecase.dto.OfferingsResponse;

/** The provider sets its jobs, tools, cities, rate, travel fee, policy and minimums (OFR-1, OFR-3 to OFR-8). A minimum left out takes Homa's default. */
public interface OfferingsSetter {

    OfferingsResponse set(OfferingsRequest request);
}
