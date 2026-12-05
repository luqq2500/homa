package com.homa.homeowner.infra.transport.controller;

/** The person who made the request, as the sign-in token proved: their Google or Apple account, such as GOOGLE:1234. */
public record SignedInHomeowner(String account) {}
