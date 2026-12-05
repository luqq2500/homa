package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.payment.usecase.port.in.PayoutReleaser;
import com.homa.reservation.usecase.port.in.CompletionReminder;
import com.homa.testsupport.Eventually;
import com.homa.testsupport.RunningHoma.Response;
import com.homa.testsupport.StubGateway.Received;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;

/**
 * Slice 3's exit check, through the real HTTP API and the real clock moved to the days it happens on: the RM220 job
 * Kemas Home does on Saturday 10:00 to 14:00 with two helpers is Completed with an after-photo, and its RM185.90 is sent
 * to Azman's payout account only after the Protection Window ends on Sunday 14:00.
 */
class JobDoneAndPaidTest {

    private static HomaApp app;

    @BeforeAll
    static void start() {
        app = new HomaApp();
    }

    @AfterAll
    static void stop() {
        app.close();
    }

    private JdbcClient jdbc() {
        return app.homa.bean(JdbcClient.class);
    }

    private static List<Received> transfers() {
        return app.payments.received().stream()
                .filter(request -> request.path().equals("/payments/transfer"))
                .toList();
    }

    @Test
    @Tag("JOB-2")
    @Tag("HANDLE-3")
    @Tag("HANDLE-4")
    @Tag("PAID-2")
    @Tag("PAID-3")
    void rm220JobPaysOutRm185Point90AfterSundayAt14() {
        app.homa.forgetEverything();
        String kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-nurul\"}");
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());
        LocalDate saturday = HomaApp.nextSaturday();
        Instant jobEnd = HomaApp.jobEnd(saturday, "14:00");
        Instant protectionWindowEnd = HomaApp.jobEnd(saturday.plusDays(1), "14:00");

        // Aisyah reserves Saturday 10:00 to 14:00 for two helpers, pays, and Azman accepts.
        Response started = app.homa.post(
                "/reservations/checkouts",
                app.aisyah(),
                """
                {"providerId": "%s", "jobs": ["kitchen cleaning", "laundry folding"], "date": "%s", "startTime": "10:00",
                 "minutes": 240, "helpers": 2}"""
                        .formatted(kemasHome, saturday));
        assertThat(started.status()).as(started.body()).isEqualTo(201);
        String reservationId = started.json().get("checkoutId").asString();
        app.homa.post("/payments/checkouts/" + reservationId, app.aisyah(), null);
        assertThat(app.paymentIsConfirmed("card-" + reservationId, reservationId).status()).isEqualTo(204);
        assertThat(app.homa.post("/reservations/" + reservationId + "/accept", app.azman(), null).status())
                .isEqualTo(200);
        assertThat(app.homa.get("/reservations/" + reservationId, app.aisyah()).json().get("totalSen").asLong())
                .isEqualTo(22_000);

        // The job ends: Azman is reminded at once and again two hours later, and nothing is paid out yet.
        app.clock.moveTo(jobEnd);
        assertThat(app.homa.bean(CompletionReminder.class).remind()).isEqualTo(1);
        assertThat(app.homa.bean(CompletionReminder.class).remind()).isZero();
        app.clock.moveTo(jobEnd.plus(Duration.ofHours(2)));
        assertThat(app.homa.bean(CompletionReminder.class).remind()).isEqualTo(1);
        assertThat(app.homa.bean(CompletionReminder.class).remind()).isZero();

        // Azman completes the job with an after-photo, and the Protection Window starts to run.
        Response completed = app.homa.post(
                "/reservations/" + reservationId + "/complete",
                app.azman(),
                "{\"afterPhotos\": [\"photos/kitchen-after.jpg\"]}");
        assertThat(completed.status()).as(completed.body()).isEqualTo(200);
        assertThat(completed.json().get("status").asString()).isEqualTo("Completed");
        assertThat(Instant.parse(completed.json().get("protectionWindowEnd").asString())).isEqualTo(protectionWindowEnd);
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(jdbc().sql("SELECT status FROM payout")
                        .query(String.class)
                        .list())
                .containsExactly("WAITING"));

        // Saturday evening and Sunday morning: the money waits.
        app.clock.moveTo(jobEnd.plus(Duration.ofHours(4)));
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isZero();
        app.clock.moveTo(protectionWindowEnd.minusSeconds(1));
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isZero();
        assertThat(transfers()).isEmpty();

        // Sunday 14:00: the platform fee of 15.5% (RM34.10) stays, and RM185.90 goes to Azman's account, once.
        app.clock.moveTo(protectionWindowEnd);
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isEqualTo(1);
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isZero();
        assertThat(transfers()).hasSize(1);
        assertThat(transfers().get(0).body()).contains("\"accountReference\":\"acct_maybank\"").contains("\"amountSen\":18590");
        assertThat(jdbc().sql("SELECT status FROM payout").query(String.class).list()).containsExactly("RELEASED");
        assertThat(app.refundsOf("card-" + reservationId)).isZero();
        JsonNode seen = app.homa.get("/reservations/" + reservationId, app.aisyah()).json();
        assertThat(seen.get("status").asString()).isEqualTo("Completed");
        assertThat(seen.get("afterPhotos").get(0).asString()).isEqualTo("photos/kitchen-after.jpg");

        app.clock.reset();
    }
}
