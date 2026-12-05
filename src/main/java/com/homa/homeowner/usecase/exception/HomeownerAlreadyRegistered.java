package com.homa.homeowner.usecase.exception;

/** The Google or Apple account already holds a homeowner account (RES-2). */
public final class HomeownerAlreadyRegistered extends RuntimeException {

    public HomeownerAlreadyRegistered(String message) {
        super(message);
    }
}
