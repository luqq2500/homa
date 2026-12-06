package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.ProviderSuspensionRequest;
import com.homa.support.usecase.dto.ProviderSuspensionResponse;

/** Support suspends the provider a customer reported, after Support resolved that report (RPT-12, RPT-13, SUP-6). */
public interface ProviderSuspender {

    ProviderSuspensionResponse suspend(ProviderSuspensionRequest request);
}
