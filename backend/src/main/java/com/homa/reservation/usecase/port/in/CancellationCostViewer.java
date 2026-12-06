package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.CancellationCostRequest;
import com.homa.reservation.usecase.dto.CancellationCostResponse;

/** The customer sees what cancelling a Reserved reservation would cost now (CNL-4 to CNL-6). */
public interface CancellationCostViewer {

    CancellationCostResponse view(CancellationCostRequest request);
}
