package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.HelperRemovalRequest;
import com.homa.provider.usecase.dto.HelperRemovalResponse;

/** The provider removes a helper (PRV-14, PRV-15, PRV-16). */
public interface HelperRemover {

    HelperRemovalResponse remove(HelperRemovalRequest request);
}
