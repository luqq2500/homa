package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.OwnerAsHelperRequest;
import com.homa.provider.usecase.dto.OwnerAsHelperResponse;

/** The owner also works as a helper (PRV-12). */
public interface OwnerAsHelperAdder {

    OwnerAsHelperResponse add(OwnerAsHelperRequest request);
}
