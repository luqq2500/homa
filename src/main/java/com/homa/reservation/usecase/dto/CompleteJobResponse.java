package com.homa.reservation.usecase.dto;

import java.time.Instant;

/** The reservation after the job was marked Completed: its status, and when its Protection Window ends. */
public record CompleteJobResponse(String status, Instant protectionWindowEnd) {}
