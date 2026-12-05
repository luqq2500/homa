package com.homa.reservation.domain;

/** How a provider takes reservations: at once, or after the provider accepts (RES-14, RES-15). */
public enum AcceptancePolicy {
    INSTANT,
    REQUEST
}
