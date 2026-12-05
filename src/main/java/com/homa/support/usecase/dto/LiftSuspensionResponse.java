package com.homa.support.usecase.dto;

import java.time.Instant;

public record LiftSuspensionResponse(String providerId, Instant liftedAt) {}
