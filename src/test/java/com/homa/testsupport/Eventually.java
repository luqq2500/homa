package com.homa.testsupport;

import java.time.Duration;
import java.time.Instant;

/** Waits for something another thread does, such as a scheduled run, without sleeping longer than it takes. */
public final class Eventually {

    private Eventually() {}

    public static void within(Duration limit, Runnable check) {
        Instant deadline = Instant.now().plus(limit);
        while (true) {
            try {
                check.run();
                return;
            } catch (AssertionError e) {
                if (Instant.now().isAfter(deadline)) {
                    throw e;
                }
                pause();
            }
        }
    }

    private static void pause() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
