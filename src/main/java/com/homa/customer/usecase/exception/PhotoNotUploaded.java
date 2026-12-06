package com.homa.customer.usecase.exception;

/** A photo was quoted that was never uploaded for this account. */
public final class PhotoNotUploaded extends RuntimeException {

    public PhotoNotUploaded(String message) {
        super(message);
    }
}
