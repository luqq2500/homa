package com.homa.feedback.infra.transport.controller;

/** The Homa staff member who made the request, identified by their verified email. */
public record SignedInStaff(String staffId) {}
