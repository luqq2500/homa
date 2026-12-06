package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ProviderCancellationRequest;
import com.homa.reservation.usecase.dto.ProviderCancellationResponse;

/** The provider cancels a Reserved reservation; the customer is refunded in full (CNL-10). */
public interface ProviderCanceller {

    ProviderCancellationResponse cancel(ProviderCancellationRequest request);
}
