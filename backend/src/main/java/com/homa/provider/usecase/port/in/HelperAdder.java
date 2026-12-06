package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.HelperAdditionRequest;
import com.homa.provider.usecase.dto.HelperAdditionResponse;

/** The provider adds a verified helper (PRV-11). */
public interface HelperAdder {

    HelperAdditionResponse add(HelperAdditionRequest request);
}
