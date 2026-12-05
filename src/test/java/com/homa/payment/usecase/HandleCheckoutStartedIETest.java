package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.ie.events.CheckoutStartedIE;
import com.homa.kernel.Money;
import com.homa.payment.domain.PaymentStatus;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HandleCheckoutStartedIETest {

    private final PaymentWorld world = new PaymentWorld();

    @Test
    @Tag("PAID-1")
    void paymentWaitsForTheCustomerToPayTheRm220HerCheckoutWasPricedAt() {
        world.theCustomerStartsHerCheckout();

        assertThat(world.payment().status()).isEqualTo(PaymentStatus.AWAITING_PAYMENT);
        assertThat(world.payment().amount()).isEqualTo(Money.ofRinggit(220));
        assertThat(world.payment().customerAccount()).isEqualTo(PaymentWorld.AISYAH);
    }

    @Test
    @Tag("PAID-1")
    void theSameCheckoutAnnouncedAgainDoesNotStartOver() {
        world.theCustomerPays();

        world.checkoutStarted.handle(new CheckoutStartedIE(
                UUID.randomUUID().toString(),
                world.clock.instant(),
                PaymentWorld.CHECKOUT,
                "aisyah-1",
                PaymentWorld.AISYAH,
                PaymentWorld.TOTAL));

        assertThat(world.payments.count()).isEqualTo(1);
        assertThat(world.payment().status()).isEqualTo(PaymentStatus.HELD);
    }
}
