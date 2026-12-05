package com.homa.payment.infra.transport.client;

import com.homa.kernel.Money;
import com.homa.payment.usecase.exception.TransferFailed;
import com.homa.payment.usecase.port.out.PaymentGateway;
import com.homa.payment.usecase.port.out.PaymentSession;
import com.homa.payment.usecase.port.out.PayoutTransferer;
import com.homa.payment.usecase.port.out.RefundSender;
import com.homa.shared.gateway.GatewayFailure;
import com.homa.shared.gateway.GatewayHttp;

/**
 * Talks to the payment gateway, which fronts the payment provider.
 *
 * <pre>
 * POST /payments/start   {"checkoutId": "...", "amountSen": 22000}
 *   -> {"paymentUrl": "https://..."}
 * POST /payments/refund  {"paymentReference": "...", "amountSen": 22000}
 *   -> {"refunded": true}
 * POST /payments/transfer {"payoutReference": "...", "accountReference": "...", "amountSen": 18590}
 *   -> {"transferred": true}
 * </pre>
 *
 * Starting a payment opens a page where the customer pays {@code amountSen}. When the customer has paid, the gateway
 * tells Homa on {@code POST /payments/confirmations}, signed as that endpoint describes. Refunding the same payment
 * reference again answers {@code refunded: true} without sending the money twice, so a refund that is tried again after
 * a failure is sent once.
 *
 * <p>A transfer sends a provider's payout to its payout account. The gateway answers {@code transferred: true} when the
 * money went to the account, and anything else, such as an error or {@code transferred: false}, when it did not. Sending
 * the same payout reference again answers {@code transferred: true} without sending the money twice, so a transfer that is
 * tried again after a failure is sent once.
 */
public final class PaymentGatewayClient implements PaymentGateway, RefundSender, PayoutTransferer {

    record StartRequest(String checkoutId, long amountSen) {}

    record StartResponse(String paymentUrl) {}

    record RefundRequest(String paymentReference, long amountSen) {}

    record RefundResponse(boolean refunded) {}

    record TransferRequest(String payoutReference, String accountReference, long amountSen) {}

    record TransferResponse(boolean transferred) {}

    private final GatewayHttp gateway;

    public PaymentGatewayClient(String baseUrl, String apiKey) {
        this.gateway = new GatewayHttp("payment gateway", baseUrl, apiKey);
    }

    @Override
    public PaymentSession startPayment(String checkoutId, Money amount) {
        return gateway.post(
                "/payments/start",
                new StartRequest(checkoutId, amount.sen()),
                StartResponse.class,
                response -> {
                    if (response.paymentUrl() == null || response.paymentUrl().isBlank()) {
                        throw new IllegalArgumentException("No payment page was given");
                    }
                    return new PaymentSession(response.paymentUrl());
                });
    }

    @Override
    public void refund(String paymentReference, Money amount) {
        boolean refunded = gateway.post(
                "/payments/refund",
                new RefundRequest(paymentReference, amount.sen()),
                RefundResponse.class,
                RefundResponse::refunded);
        if (!refunded) {
            throw new GatewayFailure("The payment gateway did not send the refund of " + paymentReference);
        }
    }

    @Override
    public void transfer(String payoutReference, String accountReference, Money amount) {
        boolean transferred;
        try {
            transferred = gateway.post(
                    "/payments/transfer",
                    new TransferRequest(payoutReference, accountReference, amount.sen()),
                    TransferResponse.class,
                    TransferResponse::transferred);
        } catch (GatewayFailure e) {
            throw new TransferFailed("The payment gateway could not send payout " + payoutReference, e);
        }
        if (!transferred) {
            throw new TransferFailed("The payment gateway did not send payout " + payoutReference);
        }
    }
}
