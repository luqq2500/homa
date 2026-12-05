package com.homa.shared.push;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writes the notification to the log and sends nothing. The push vendor is not chosen yet, so this stands in for it.
 * Replace it with the vendor's sender, in the one place the application wires it.
 */
public final class LoggingPushSender implements PushSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingPushSender.class);

    @Override
    public void send(String recipientId, String message) {
        log.info("Push notification not sent, no push vendor is configured: recipient={} message={}", recipientId, message);
    }
}
