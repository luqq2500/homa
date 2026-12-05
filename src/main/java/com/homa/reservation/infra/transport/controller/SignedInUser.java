package com.homa.reservation.infra.transport.controller;

/**
 * The person who made the request, as the sign-in token proved: their Google or Apple account, such as GOOGLE:1234. A
 * user is a customer of some reservations and a provider of others, so which one they are is decided by the reservation.
 */
public record SignedInUser(String account) {}
