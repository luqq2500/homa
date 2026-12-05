package com.homa.reservation.infra.transport.controller;

/** The Homa Support agent who made the request, identified by their verified email. */
public record SignedInSupportAgent(String agentId) {}
