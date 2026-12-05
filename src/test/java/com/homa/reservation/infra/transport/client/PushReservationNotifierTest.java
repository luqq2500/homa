package com.homa.reservation.infra.transport.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PushReservationNotifierTest {

    private final List<String> sent = new ArrayList<>();
    private final PushReservationNotifier notifier =
            new PushReservationNotifier((recipient, message) -> sent.add(recipient + ": " + message));

    @Test
    @Tag("HANDLE-3")
    void aisyahIsToldTheJobIsCompletedWithTheAfterPhoto() {
        notifier.jobCompleted("GOOGLE:google-aisyah", "reservation-1", "photos/kitchen.jpg");

        assertThat(sent)
                .containsExactly(
                        "GOOGLE:google-aisyah: Your job is Completed. After-photo: photos/kitchen.jpg. Reservation reservation-1.");
    }

    @Test
    @Tag("HANDLE-4")
    void theProviderIsRemindedToMarkTheEndedJobCompleted() {
        notifier.completionReminder("GOOGLE:google-azman", "reservation-1");

        assertThat(sent)
                .containsExactly(
                        "GOOGLE:google-azman: The job for reservation reservation-1 has ended. Mark it Completed with an after-photo.");
    }
}
