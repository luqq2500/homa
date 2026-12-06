package com.homa.payment.usecase.port.in;

import com.homa.payment.usecase.dto.EarningsRequest;
import com.homa.payment.usecase.dto.EarningsResponse;

/** The provider's earnings: each payout's amount, Homa's fee and what it gets (ERN-1), whether it waits and why or when it was paid (ERN-2), and the total paid in a month (ERN-3). */
public interface EarningsViewer {

    EarningsResponse view(EarningsRequest request);
}
