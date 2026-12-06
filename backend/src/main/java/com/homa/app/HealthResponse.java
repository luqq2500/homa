package com.homa.app;

import io.swagger.v3.oas.annotations.media.Schema;

/** The answer of {@code GET /health}. */
public record HealthResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "UP") String status) {}
