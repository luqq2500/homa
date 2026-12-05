package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ChangePayoutAccountRequest;
import com.homa.provider.usecase.dto.ChangePayoutAccountResponse;

public interface PayoutAccountChanger {

    ChangePayoutAccountResponse change(ChangePayoutAccountRequest request);
}
