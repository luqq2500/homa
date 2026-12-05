package com.homa.customer.usecase.port.out;

import com.homa.ie.port.CustomerIE;

public interface CustomerIEPublisher {

    void publish(CustomerIE event);
}
