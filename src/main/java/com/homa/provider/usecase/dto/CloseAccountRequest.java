package com.homa.provider.usecase.dto;

/** The signed-in provider closes its account (SETUP-8). */
public record CloseAccountRequest(String signInProvider, String signInSubject) {}
