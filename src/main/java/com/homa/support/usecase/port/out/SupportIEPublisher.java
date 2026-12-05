package com.homa.support.usecase.port.out;

import com.homa.ie.port.SupportIE;

public interface SupportIEPublisher {

    void publish(SupportIE event);
}
