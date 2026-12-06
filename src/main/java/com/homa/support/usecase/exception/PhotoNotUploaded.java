package com.homa.support.usecase.exception;

/** A photo was quoted that was never uploaded for this reservation. */
public final class PhotoNotUploaded extends RuntimeException {

    public PhotoNotUploaded(String message) {
        super(message);
    }
}
