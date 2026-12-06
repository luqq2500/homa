package com.homa.reservation.usecase.exception;

/** A photo was quoted that was never uploaded for this reservation. */
public final class PhotoNotUploaded extends RuntimeException {

    public PhotoNotUploaded(String message) {
        super(message);
    }
}
