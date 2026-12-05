package com.homa.shared.gateway;

/** An external service did not answer as it should. */
public final class GatewayFailure extends RuntimeException {

    public GatewayFailure(String message) {
        super(message);
    }

    public GatewayFailure(String message, Throwable cause) {
        super(message, cause);
    }
}
