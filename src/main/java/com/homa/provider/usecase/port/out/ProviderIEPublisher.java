package com.homa.provider.usecase.port.out;

import com.homa.ie.port.ProviderIE;

public interface ProviderIEPublisher {

    void publish(ProviderIE event);
}
