package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ProviderPageResponse;
import com.homa.provider.usecase.dto.ViewProviderPageRequest;

public interface ProviderPageViewer {

    ProviderPageResponse view(ViewProviderPageRequest request);
}
