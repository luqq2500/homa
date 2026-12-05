package com.homa.chat.infra.transport.controller;

/** The Homa Support agent who made the request, identified by their verified email. */
public record SignedInSupportAgent(String agentId) {}
