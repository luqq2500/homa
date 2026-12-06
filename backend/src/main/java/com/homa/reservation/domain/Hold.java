package com.homa.reservation.domain;

import com.homa.kernel.TimeInterval;

/** The helpers a Requested or Reserved reservation holds, from the job start until the job end plus the buffer (CAL-3). */
public record Hold(String reservationId, int helpers, TimeInterval interval) {}
