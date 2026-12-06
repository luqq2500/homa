package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.HelperReactivationRequest;
import com.homa.provider.usecase.dto.HelperReactivationResponse;

/** The provider reactivates a helper (PRV-13, PRV-14). */
public interface HelperReactivator {

    HelperReactivationResponse reactivate(HelperReactivationRequest request);
}
