package com.homa.payment.usecase.port.in;

import com.homa.payment.usecase.dto.PayoutReleaseRequest;
import com.homa.payment.usecase.dto.PayoutReleaseResponse;

/** Releases every payout that is due: Completed, the Protection Window over, every report resolved and the payout account verified (RES-23, RES-25). Runs on a schedule. */
public interface DuePayoutReleaser {

    PayoutReleaseResponse releaseDue(PayoutReleaseRequest request);
}
