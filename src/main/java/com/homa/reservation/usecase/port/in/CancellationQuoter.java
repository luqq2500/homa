package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.QuoteCancellationRequest;
import com.homa.reservation.usecase.dto.QuoteCancellationResponse;

/** A customer sees what cancelling costs right now. */
public interface CancellationQuoter {

    QuoteCancellationResponse quote(QuoteCancellationRequest request);
}
