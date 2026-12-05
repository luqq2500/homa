package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.FindProvidersRequest;
import com.homa.provider.usecase.dto.FindProvidersResponse;

public interface ProviderFinder {

    FindProvidersResponse find(FindProvidersRequest request);
}
