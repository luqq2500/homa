package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.AddHelperRequest;
import com.homa.provider.usecase.dto.AddHelperResponse;

public interface HelperAdder {

    AddHelperResponse add(AddHelperRequest request);
}
