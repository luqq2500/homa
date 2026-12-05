package com.homa.reservation.domain;

/** Why a paid checkout cannot become a reservation (RES-12). */
public enum RejectionReason {
    /** The provider's time is no longer free: another payment was confirmed first, or the calendar changed. */
    SLOT_TAKEN,
    /** The homeowner already has a Requested or Reserved reservation at that time (RES-11). */
    HOMEOWNER_BUSY,
    /** The provider can no longer be reserved for this job: suspended or closed, or too little notice is left. */
    NOT_RESERVABLE
}
