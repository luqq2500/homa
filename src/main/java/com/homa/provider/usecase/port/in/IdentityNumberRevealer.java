package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.RevealIdentityNumberRequest;
import com.homa.provider.usecase.dto.RevealIdentityNumberResponse;

public interface IdentityNumberRevealer {

    RevealIdentityNumberResponse reveal(RevealIdentityNumberRequest request);
}
