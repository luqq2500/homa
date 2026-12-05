package com.homa.payment.infra.transport.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.payment.usecase.exception.TransferFailed;
import com.homa.payment.usecase.port.out.PaymentSession;
import com.homa.shared.gateway.GatewayFailure;
import com.homa.testsupport.StubGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PaymentGatewayClientTest {

    @Test
    @Tag("PAID-1")
    void aPaymentIsStartedForTheCheckoutAndTheAmountToPay() {
        try (StubGateway gateway = new StubGateway()
                .answers("/payments/start", 200, "{\"paymentUrl\": \"https://pay.example/checkout-1\"}")) {
            PaymentGatewayClient client = new PaymentGatewayClient(gateway.url(), "secret-key");

            PaymentSession session = client.startPayment("checkout-1", Money.ofRinggit(220));

            assertThat(session).isEqualTo(new PaymentSession("https://pay.example/checkout-1"));
            assertThat(gateway.lastReceived().authorization()).isEqualTo("Bearer secret-key");
            assertThat(gateway.lastReceived().body()).isEqualTo("{\"checkoutId\":\"checkout-1\",\"amountSen\":22000}");
        }
    }

    @Test
    @Tag("PAID-1")
    void anAnswerWithoutAPaymentPageIsAGatewayFailure() {
        try (StubGateway gateway = new StubGateway().answers("/payments/start", 200, "{\"paymentUrl\": \" \"}")) {
            PaymentGatewayClient client = new PaymentGatewayClient(gateway.url(), "k");

            assertThatThrownBy(() -> client.startPayment("checkout-1", Money.ofRinggit(220)))
                    .isInstanceOf(GatewayFailure.class);
        }
    }

    @Test
    @Tag("PAID-1")
    void aGatewayThatIsDownIsAGatewayFailure() {
        try (StubGateway gateway = new StubGateway().answers("/payments/start", 503, "{}")) {
            PaymentGatewayClient client = new PaymentGatewayClient(gateway.url(), "k");

            assertThatThrownBy(() -> client.startPayment("checkout-1", Money.ofRinggit(220)))
                    .isInstanceOf(GatewayFailure.class);
        }
    }

    @Test
    @Tag("RES-12")
    void aRefundNamesThePaymentAndTheAmountToSendBack() {
        try (StubGateway gateway = new StubGateway().answers("/payments/refund", 200, "{\"refunded\": true}")) {
            PaymentGatewayClient client = new PaymentGatewayClient(gateway.url(), "secret-key");

            client.refund("card-1", Money.ofRinggit(220));

            assertThat(gateway.lastReceived().authorization()).isEqualTo("Bearer secret-key");
            assertThat(gateway.lastReceived().body()).isEqualTo("{\"paymentReference\":\"card-1\",\"amountSen\":22000}");
        }
    }

    @Test
    @Tag("RES-12")
    void aRefundTheGatewayDidNotSendIsAGatewayFailureSoItIsTriedAgain() {
        try (StubGateway gateway = new StubGateway().answers("/payments/refund", 200, "{\"refunded\": false}")) {
            PaymentGatewayClient client = new PaymentGatewayClient(gateway.url(), "k");

            assertThatThrownBy(() -> client.refund("card-1", Money.ofRinggit(220))).isInstanceOf(GatewayFailure.class);
        }
    }

    @Test
    @Tag("RES-12")
    void aRefundThatTheGatewayRefusedIsAGatewayFailure() {
        try (StubGateway gateway = new StubGateway().answers("/payments/refund", 500, "{}")) {
            PaymentGatewayClient client = new PaymentGatewayClient(gateway.url(), "k");

            assertThatThrownBy(() -> client.refund("card-1", Money.ofRinggit(220))).isInstanceOf(GatewayFailure.class);
        }
    }

    @Test
    @Tag("PAID-3")
    void aTransferNamesThePayoutTheAccountAndTheAmountLeftAfterTheFee() {
        try (StubGateway gateway = new StubGateway().answers("/payments/transfer", 200, "{\"transferred\": true}")) {
            PaymentGatewayClient client = new PaymentGatewayClient(gateway.url(), "secret-key");

            client.transfer("reservation-1", "acct_maybank", Money.ofSen(18_590));

            assertThat(gateway.lastReceived().path()).isEqualTo("/payments/transfer");
            assertThat(gateway.lastReceived().authorization()).isEqualTo("Bearer secret-key");
            assertThat(gateway.lastReceived().body())
                    .isEqualTo("{\"payoutReference\":\"reservation-1\",\"accountReference\":\"acct_maybank\",\"amountSen\":18590}");
        }
    }

    @Test
    @Tag("PAID-6")
    void aTransferTheGatewayDidNotSendFailsSoItCanBeTriedOnceMore() {
        try (StubGateway gateway = new StubGateway().answers("/payments/transfer", 200, "{\"transferred\": false}")) {
            PaymentGatewayClient client = new PaymentGatewayClient(gateway.url(), "k");

            assertThatThrownBy(() -> client.transfer("reservation-1", "acct_maybank", Money.ofRinggit(185)))
                    .isInstanceOf(TransferFailed.class)
                    .hasMessage("The payment gateway did not send payout reservation-1");
        }
    }

    @Test
    @Tag("PAID-6")
    void aTransferTheGatewayRefusedFails() {
        try (StubGateway gateway = new StubGateway().answers("/payments/transfer", 500, "{}")) {
            PaymentGatewayClient client = new PaymentGatewayClient(gateway.url(), "k");

            assertThatThrownBy(() -> client.transfer("reservation-1", "acct_maybank", Money.ofRinggit(185)))
                    .isInstanceOf(TransferFailed.class)
                    .hasMessage("The payment gateway could not send payout reservation-1")
                    .hasCauseInstanceOf(GatewayFailure.class);
        }
    }

    @Test
    @Tag("PAID-6")
    void aTransferToAGatewayThatIsNotConfiguredFails() {
        PaymentGatewayClient client = new PaymentGatewayClient("", "k");

        assertThatThrownBy(() -> client.transfer("reservation-1", "acct_maybank", Money.ofRinggit(185)))
                .isInstanceOf(TransferFailed.class);
    }
}
