package com.homa.reservation.domain;

/** Instant reserves at once (RES-12); Request waits for the provider to accept by the deadline (RES-13). */
public enum AcceptancePolicy {
    INSTANT,
    REQUEST
}
