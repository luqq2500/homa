package com.homa.payment.infra.transport.controller;

import com.homa.payment.usecase.dto.PayCheckoutRequest;
import com.homa.payment.usecase.dto.PayCheckoutResponse;
import com.homa.payment.usecase.dto.RecordPaymentConfirmationRequest;
import com.homa.payment.usecase.port.in.CheckoutPayer;
import com.homa.payment.usecase.port.in.PaymentConfirmationRecorder;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/**
 * Where a customer pays a checkout, and where the payment provider says a payment was confirmed. A confirmation is
 * accepted only with the provider's signature, so no one else can make a checkout look paid.
 */
@RestController
@RequestMapping("/payments")
public class PaymentController {

    record Confirmation(String paymentReference, String checkoutId, Instant confirmedAt) {}

    private final JsonMapper json = JsonMapper.builder().build();
    private final CheckoutPayer payer;
    private final PaymentConfirmationRecorder recorder;

    public PaymentController(CheckoutPayer payer, PaymentConfirmationRecorder recorder) {
        this.payer = payer;
        this.recorder = recorder;
    }

    @PostMapping("/checkouts/{checkoutId}")
    public PayCheckoutResponse pay(SignedInPayer payer, @PathVariable("checkoutId") String checkoutId) {
        return this.payer.pay(new PayCheckoutRequest(payer.account(), checkoutId));
    }

    @PostMapping("/confirmations")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(VerifiedPaymentConfirmation confirmation) {
        Confirmation sent = json.readValue(confirmation.body(), Confirmation.class);
        recorder.record(
                new RecordPaymentConfirmationRequest(sent.paymentReference(), sent.checkoutId(), sent.confirmedAt()));
    }
}
