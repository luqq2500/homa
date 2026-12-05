package com.homa.provider.infra.transport.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.provider.domain.PersonId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PushOwnerNotifierTest {

    private final List<String> sent = new ArrayList<>();
    private final PushOwnerNotifier notifier = new PushOwnerNotifier((recipient, message) -> sent.add(recipient + ": " + message));
    private final PersonId azman = new PersonId("azman-1");

    @Test
    @Tag("OFFER-5")
    void theOwnerIsToldCalendarSyncFailedAndLastCalendarIsUsed() {
        notifier.calendarSyncFailed(azman);

        assertThat(sent)
                .containsExactly("azman-1: Homa could not read one of your calendars. It is using the last calendar it read.");
    }

    @Test
    @Tag("SETUP-7")
    void theOwnerIsToldThePayoutAccountChanged() {
        notifier.payoutAccountChanged(azman);

        assertThat(sent)
                .containsExactly("azman-1: Your payout account was changed. If this was not you, contact Homa Support.");
    }
}
