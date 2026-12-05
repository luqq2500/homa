package com.homa.support.usecase.dto;

import java.time.Instant;

public record SuspendProviderResponse(String providerId, Instant suspendedAt) {}
