package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ReactivateHelperRequest;

public interface HelperReactivator {

    void reactivate(ReactivateHelperRequest request);
}
