package com.homa.payment.usecase.port.out;

import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Payment;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository {

    Optional<Payment> find(CheckoutId checkoutId);

    /** Every payment made with a Google or Apple account, oldest first. */
    List<Payment> findOfCustomer(String account);

    /**
     * Stores a new payment, or a change to one that was loaded. Fails with a concurrent change when another change was
     * recorded since the payment was loaded, so the first confirmed payment counts (RES-13).
     */
    void save(Payment payment);
}
