package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.HelperDeactivationRequest;
import com.homa.provider.usecase.dto.HelperDeactivationResponse;

/** The provider deactivates a helper (PRV-13, PRV-15, PRV-16). */
public interface HelperDeactivator {

    HelperDeactivationResponse deactivate(HelperDeactivationRequest request);
}
