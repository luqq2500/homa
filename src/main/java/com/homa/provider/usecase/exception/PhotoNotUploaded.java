package com.homa.provider.usecase.exception;

/** A photo was quoted that was never uploaded for this person. */
public final class PhotoNotUploaded extends RuntimeException {

    public PhotoNotUploaded(String message) {
        super(message);
    }
}
