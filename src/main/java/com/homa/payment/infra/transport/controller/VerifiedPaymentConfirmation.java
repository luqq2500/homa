package com.homa.payment.infra.transport.controller;

/** The body of a payment confirmation, after its signature was checked: the payment provider sent exactly this. */
public record VerifiedPaymentConfirmation(String body) {}
