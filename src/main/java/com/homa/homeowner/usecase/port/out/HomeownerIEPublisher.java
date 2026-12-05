package com.homa.homeowner.usecase.port.out;

import com.homa.ie.port.HomeownerIE;

public interface HomeownerIEPublisher {

    void publish(HomeownerIE event);
}
