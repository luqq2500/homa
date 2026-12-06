package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ProviderActionRequest;
import com.homa.provider.usecase.dto.ProviderActionResponse;

/** Only the owner acts for the provider: accepting, completing, reporting and settings (PRV-7). */
public interface ProviderActions {

    ProviderActionResponse authorize(ProviderActionRequest request);
}
