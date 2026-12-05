package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

/** Startup gate: the whole application, migrated and wired, answers within the budget of a cold deployable. */
class ColdStartTest {

    private static final Duration BUDGET = Duration.ofSeconds(10);

    @Test
    void coldStartIsWithinBudget() {
        long began = System.nanoTime();

        try (HomaApp app = new HomaApp()) {
            Duration took = Duration.ofNanos(System.nanoTime() - began);

            assertThat(app.homa.get("/health", null).status()).isEqualTo(200);
            assertThat(took).isLessThan(BUDGET);
            System.out.println("Homa started in " + took.toMillis() + " ms");
        }
    }
}
