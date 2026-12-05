package com.homa.shared.push;

/** Sends a push notification to a person's devices. */
public interface PushSender {

    void send(String recipientId, String message);
}
