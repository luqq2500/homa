package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.PayoutAccountRequest;
import com.homa.provider.usecase.dto.PayoutAccountResponse;

/** A provider sets or changes its payout account (PRV-5, PRV-9). */
public interface PayoutAccountSetter {

    PayoutAccountResponse set(PayoutAccountRequest request);
}
