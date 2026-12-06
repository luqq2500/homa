package com.homa.chat.usecase.exception;

/** A photo was quoted that was never uploaded for this chat. */
public final class PhotoNotUploaded extends RuntimeException {

    public PhotoNotUploaded(String message) {
        super(message);
    }
}
