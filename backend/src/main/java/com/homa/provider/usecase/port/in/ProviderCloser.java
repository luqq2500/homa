package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ProviderClosureRequest;
import com.homa.provider.usecase.dto.ProviderClosureResponse;

/** The provider closes its account, if nothing is Requested or Reserved (PRV-10). */
public interface ProviderCloser {

    ProviderClosureResponse close(ProviderClosureRequest request);
}
