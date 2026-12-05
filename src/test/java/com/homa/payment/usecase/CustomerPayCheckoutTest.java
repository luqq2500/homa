package com.homa.payment.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.domain.exception.PaymentRuleViolation;
import com.homa.payment.usecase.dto.PayCheckoutRequest;
import com.homa.payment.usecase.dto.PayCheckoutResponse;
import com.homa.payment.usecase.exception.PaymentNotFound;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CustomerPayCheckoutTest {

    private final PaymentWorld world = new PaymentWorld();

    @Test
    @Tag("PAID-1")
    void theCustomerPaysHerCheckoutOnThePageThePaymentProviderOpensForHer() {
        world.theCustomerStartsHerCheckout();

        PayCheckoutResponse response =
                world.pay.pay(new PayCheckoutRequest(PaymentWorld.AISYAH, PaymentWorld.CHECKOUT));

        assertThat(response.paymentUrl()).isEqualTo("https://pay.example/checkout-1/1");
        assertThat(response.amountSen()).isEqualTo(Money.ofRinggit(220).sen());
        assertThat(world.gateway.started())
                .containsExactly(new StubPaymentGateway.Started(PaymentWorld.CHECKOUT, Money.ofRinggit(220)));
    }

    @Test
    @Tag("RES-13")
    void theCustomerCanTryAgainWhileHerFirstPaymentIsNotConfirmed() {
        world.theCustomerStartsHerCheckout();
        world.pay.pay(new PayCheckoutRequest(PaymentWorld.AISYAH, PaymentWorld.CHECKOUT));

        PayCheckoutResponse again =
                world.pay.pay(new PayCheckoutRequest(PaymentWorld.AISYAH, PaymentWorld.CHECKOUT));

        assertThat(again.paymentUrl()).isEqualTo("https://pay.example/checkout-1/2");
        assertThat(world.gateway.started()).hasSize(2);
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutThatIsNotTheCustomersCannotBePaidByAnotherCustomer() {
        world.theCustomerStartsHerCheckout();

        assertThatThrownBy(() -> world.pay.pay(new PayCheckoutRequest("GOOGLE:google-mei", PaymentWorld.CHECKOUT)))
                .isInstanceOf(PaymentNotFound.class)
                .hasMessage("There is no checkout checkout-1 for you to pay");
        assertThat(world.gateway.started()).isEmpty();
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutPaymentNeverHeardOfCannotBePaid() {
        assertThatThrownBy(() -> world.pay.pay(new PayCheckoutRequest(PaymentWorld.AISYAH, "nothing")))
                .isInstanceOf(PaymentNotFound.class);
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutThatIsAlreadyPaidTakesNoMorePayments() {
        world.theCustomerPays();

        assertThatThrownBy(() -> world.pay.pay(new PayCheckoutRequest(PaymentWorld.AISYAH, PaymentWorld.CHECKOUT)))
                .isInstanceOf(PaymentRuleViolation.class)
                .hasMessage("This checkout is not waiting for a payment. It is Held");
        assertThat(world.gateway.started()).isEmpty();
    }
}
