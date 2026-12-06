package com.homa.reservation.usecase.exception;

/** Completion media must be live media, taken in the Homa app with its location and time (RES-19). */
public final class MediaNotLive extends RuntimeException {

    public MediaNotLive(String message) {
        super(message);
    }
}
