package com.homa.provider.usecase.dto;

public record ReactivateHelperRequest(String signInProvider, String signInSubject, String personId) {}
