package com.homa.shared.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RetryingTest {

    private final AtomicInteger calls = new AtomicInteger();

    @Test
    @Tag("CHANGE-3")
    void aChangeThatLostToAnotherIsTriedAgainFromWhatIsStoredNow() {
        String result = Retrying.onConcurrentChange(() -> {
            if (calls.incrementAndGet() < 3) {
                throw new ConcurrentChange("someone else was first");
            }
            return "done on the third try";
        });

        assertThat(result).isEqualTo("done on the third try");
        assertThat(calls).hasValue(3);
    }

    @Test
    @Tag("CHANGE-3")
    void aChangeThatKeepsLosingIsGivenUpAfterFourTries() {
        assertThatThrownBy(() -> Retrying.onConcurrentChange(() -> {
                    calls.incrementAndGet();
                    throw new ConcurrentChange("always second");
                }))
                .isInstanceOf(ConcurrentChange.class)
                .hasMessage("always second");

        assertThat(calls).hasValue(Retrying.ATTEMPTS);
        assertThat(Retrying.ATTEMPTS).isEqualTo(4);
    }

    @Test
    void anyOtherFailureIsNotTriedAgain() {
        assertThatThrownBy(() -> Retrying.onConcurrentChange(() -> {
                    calls.incrementAndGet();
                    throw new IllegalStateException("a rule was broken");
                }))
                .isInstanceOf(IllegalStateException.class);

        assertThat(calls).hasValue(1);
    }

    @Test
    void workThatSucceedsRunsOnce() {
        Retrying.onConcurrentChange((Runnable) calls::incrementAndGet);

        assertThat(calls).hasValue(1);
    }
}
