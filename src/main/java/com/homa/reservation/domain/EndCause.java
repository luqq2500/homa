package com.homa.reservation.domain;

/** Why a reservation ended as Cancelled: who cancelled it. Provider cancellations count toward suspension (HANDLE-2). */
public enum EndCause {
    CUSTOMER_CANCELLED,
    PROVIDER_CANCELLED
}
