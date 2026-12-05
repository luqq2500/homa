package com.homa.payment.infra.event;

import com.homa.ie.port.PaymentIE;
import com.homa.payment.usecase.port.out.PaymentIEPublisher;
import com.homa.shared.outbox.OutboxPublisher;

/** The Payment context's one event publisher: the event goes to the outbox in the transaction that changed the state. */
public final class OutboxPaymentIEPublisher implements PaymentIEPublisher {

    private final OutboxPublisher outbox;

    public OutboxPaymentIEPublisher(OutboxPublisher outbox) {
        this.outbox = outbox;
    }

    @Override
    public void publish(PaymentIE event) {
        outbox.publish(event);
    }
}
