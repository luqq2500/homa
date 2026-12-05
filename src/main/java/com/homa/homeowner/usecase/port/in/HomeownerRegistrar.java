package com.homa.homeowner.usecase.port.in;

import com.homa.homeowner.usecase.dto.RegisterHomeownerRequest;
import com.homa.homeowner.usecase.dto.RegisterHomeownerResponse;

public interface HomeownerRegistrar {

    RegisterHomeownerResponse register(RegisterHomeownerRequest request);
}
