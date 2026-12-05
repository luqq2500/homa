package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.CloseAccountRequest;

public interface ProviderCloser {

    void close(CloseAccountRequest request);
}
