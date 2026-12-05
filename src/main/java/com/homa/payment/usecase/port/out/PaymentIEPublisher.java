package com.homa.payment.usecase.port.out;

import com.homa.ie.port.PaymentIE;

public interface PaymentIEPublisher {

    void publish(PaymentIE event);
}
