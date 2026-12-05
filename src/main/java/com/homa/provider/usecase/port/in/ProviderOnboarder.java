package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.OnboardProviderRequest;
import com.homa.provider.usecase.dto.OnboardProviderResponse;

public interface ProviderOnboarder {

    OnboardProviderResponse onboard(OnboardProviderRequest request);
}
