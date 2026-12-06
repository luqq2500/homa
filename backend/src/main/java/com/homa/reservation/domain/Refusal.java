package com.homa.reservation.domain;

/** Why a provider can't take a reservation: the rule, and in words. */
public record Refusal(String rule, String reason) {}
