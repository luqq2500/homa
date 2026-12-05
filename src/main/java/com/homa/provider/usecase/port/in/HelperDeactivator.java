package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.DeactivateHelperRequest;

public interface HelperDeactivator {

    void deactivate(DeactivateHelperRequest request);
}
