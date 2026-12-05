package com.homa.payment.usecase;

import com.homa.ie.port.PaymentIE;
import com.homa.payment.usecase.port.out.PaymentIEPublisher;
import java.util.ArrayList;
import java.util.List;

/** Remembers every event the Payment context published. */
final class RecordingPaymentIEPublisher implements PaymentIEPublisher {

    private final List<PaymentIE> published = new ArrayList<>();

    @Override
    public void publish(PaymentIE event) {
        published.add(event);
    }

    List<PaymentIE> published() {
        return published;
    }
}
