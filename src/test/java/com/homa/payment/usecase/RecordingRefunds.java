package com.homa.payment.usecase;

import com.homa.kernel.Money;
import com.homa.payment.usecase.port.out.RefundSender;
import java.util.ArrayList;
import java.util.List;

/** A payment provider that sends every refund it is asked to, and remembers it. */
final class RecordingRefunds implements RefundSender {

    record Sent(String paymentReference, Money amount) {}

    private final List<Sent> sent = new ArrayList<>();

    @Override
    public void refund(String paymentReference, Money amount) {
        sent.add(new Sent(paymentReference, amount));
    }

    List<Sent> sent() {
        return sent;
    }
}
