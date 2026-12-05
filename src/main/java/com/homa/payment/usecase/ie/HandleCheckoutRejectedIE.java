package com.homa.payment.usecase.ie;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.payment.usecase.port.in.CheckoutRejectedIEHandler;
import com.homa.payment.usecase.port.out.Ledger;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.RefundSender;
import java.time.Clock;

/** A paid checkout could not become a reservation: the customer gets all of it back at once (RES-12). */
public final class HandleCheckoutRejectedIE implements CheckoutRejectedIEHandler {

    private final HeldPaymentRefund refund;

    public HandleCheckoutRejectedIE(PaymentRepository payments, RefundSender refunds, Ledger ledger, Clock clock) {
        this.refund = new HeldPaymentRefund(payments, refunds, ledger, clock);
    }

    @Override
    public void handle(CheckoutRejectedIE event) {
        refund.refundInFull(refund.ofCheckout(event.checkoutId()));
    }
}
