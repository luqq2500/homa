package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.CustomerCancellationRequest;
import com.homa.reservation.usecase.dto.CustomerCancellationResponse;

/** The customer cancels a Reserved reservation (CNL-4 to CNL-6, CNL-8). */
public interface CustomerCanceller {

    CustomerCancellationResponse cancel(CustomerCancellationRequest request);
}
