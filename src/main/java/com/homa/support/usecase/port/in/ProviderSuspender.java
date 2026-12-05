package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.SuspendProviderRequest;
import com.homa.support.usecase.dto.SuspendProviderResponse;

/** Support suspends a provider until it lifts the suspension (REPORT-10). */
public interface ProviderSuspender {

    SuspendProviderResponse suspend(SuspendProviderRequest request);
}
