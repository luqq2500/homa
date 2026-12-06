package com.homa.payment.usecase.port.in;

import com.homa.payment.usecase.dto.TransferRetryRequest;
import com.homa.payment.usecase.dto.TransferRetryResponse;

/** Retries a failed transfer once; if it fails again Support takes over (RES-27). Runs on a schedule. */
public interface TransferRetrier {

    TransferRetryResponse retry(TransferRetryRequest request);
}
