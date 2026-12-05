package com.homa.shared.persistence;

import java.util.function.Supplier;

/** Starts a unit of work again when another change was recorded first. Each attempt is a whole new transaction. */
public final class Retrying {

    public static final int ATTEMPTS = 4;

    private Retrying() {}

    /** Runs {@code work}, and runs it again, up to {@link #ATTEMPTS} times in all, while it loses to another change. */
    public static <T> T onConcurrentChange(Supplier<T> work) {
        for (int attempt = 1; ; attempt++) {
            try {
                return work.get();
            } catch (ConcurrentChange e) {
                if (attempt == ATTEMPTS) {
                    throw e;
                }
            }
        }
    }

    public static void onConcurrentChange(Runnable work) {
        onConcurrentChange(() -> {
            work.run();
            return null;
        });
    }
}
