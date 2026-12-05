package com.homa.provider.usecase.dto;

public record DeactivateHelperRequest(String signInProvider, String signInSubject, String personId) {}
