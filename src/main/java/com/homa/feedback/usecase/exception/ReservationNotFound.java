package com.homa.feedback.usecase.exception;

/** There is no Completed reservation of the caller's to rate, whether it is not Completed yet or is not theirs. */
public final class ReservationNotFound extends RuntimeException {

    public ReservationNotFound(String message) {
        super(message);
    }
}
