package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.SuspendedProvidersRequest;
import com.homa.support.usecase.dto.SuspendedProvidersResponse;

/** The providers that are suspended, so Support can lift a suspension at any time (SUP-6). */
public interface SuspendedProvidersViewer {

    SuspendedProvidersResponse view(SuspendedProvidersRequest request);
}
