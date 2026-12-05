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
    void theCustomerIsToldTheJobIsCompletedWithTheAfterPhoto() {
        notifier.jobCompleted("GOOGLE:google-aisyah", "reservation-1", "photos/kitchen.jpg");

        assertThat(sent)
                .containsExactly(
                        "GOOGLE:google-aisyah: Your job is Completed. After-photo: photos/kitchen.jpg. Reservation reservation-1.");
    }

    @Test
    @Tag("RES-16")
    void theProviderIsToldOfANewRequestAndItsDeadline() {
        notifier.newRequest("GOOGLE:google-azman", "reservation-1", java.time.Instant.parse("2026-12-08T12:00:00Z"));

        assertThat(sent)
                .containsExactly(
                        "GOOGLE:google-azman: New request reservation-1. Answer it before 2026-12-08T12:00:00Z.");
    }

    @Test
    @Tag("RES-15")
    void theCustomerIsToldOfEachAnswerToHerRequest() {
        notifier.reserved("GOOGLE:google-aisyah", "reservation-1");
        notifier.declined("GOOGLE:google-aisyah", "reservation-2");
        notifier.expired("GOOGLE:google-aisyah", "reservation-3");

        assertThat(sent)
                .containsExactly(
                        "GOOGLE:google-aisyah: Your reservation reservation-1 is Reserved.",
                        "GOOGLE:google-aisyah: Your request reservation-2 was declined. You are refunded in full.",
                        "GOOGLE:google-aisyah: Your request reservation-3 got no answer in time. You are refunded in full.");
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
