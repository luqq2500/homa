package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.payment.usecase.port.in.PayoutReleaser;
import com.homa.testsupport.Eventually;
import com.homa.testsupport.RunningHoma.Response;
import com.homa.testsupport.StubGateway.Received;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Slice 4's exit check, through the real HTTP API and the clock moved to the days it happens on: every row of the Money
 * outcomes table that cancelling decides. Aisyah's RM220 job is Saturday 10:00 to 14:00 with two helpers. Whatever she
 * pays Kemas Home waits for the Protection Window to end on Sunday 14:00, and then 15.5% stays with Homa.
 */
class CancelAndRefundTest {

    private static HomaApp app;

    @BeforeAll
    static void start() {
        app = new HomaApp();
    }

    @AfterAll
    static void stop() {
        app.close();
    }

    private final LocalDate saturday = HomaApp.nextSaturday();
    private final Instant jobStart = HomaApp.jobEnd(saturday, "10:00");
    private final Instant protectionWindowEnd = HomaApp.jobEnd(saturday.plusDays(1), "14:00");
    private String kemasHome;

    @BeforeEach
    void theProviderHasTwoHelpersAndACustomerExists() {
        app.homa.forgetEverything();
        app.payments.forgetReceived();
        kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-nurul\"}");
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());
    }

    @AfterEach
    void theClockRunsOnTheRealTimeAgain() {
        app.clock.reset();
    }

    private JdbcClient jdbc() {
        return app.homa.bean(JdbcClient.class);
    }

    /** Aisyah pays for the Saturday job and Azman accepts it. The reservation ID is also the checkout ID. */
    private String aReservedJob() {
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
        return reservationId;
    }

    private List<Received> refundsOf(String reservationId) {
        return app.payments.received().stream()
                .filter(request -> request.path().equals("/payments/refund"))
                .filter(request -> request.body().contains("\"card-" + reservationId + "\""))
                .toList();
    }

    private static List<Received> transfers() {
        return app.payments.received().stream()
                .filter(request -> request.path().equals("/payments/transfer"))
                .toList();
    }

    private void theRefundIsSentAtOnce(String reservationId, long amountSen) {
        Eventually.within(Duration.ofSeconds(10), () -> {
            assertThat(refundsOf(reservationId)).hasSize(1);
            assertThat(refundsOf(reservationId).get(0).body()).contains("\"amountSen\":" + amountSen);
        });
    }

    private void theFeeWaitsAndThenTheProviderIsPaid(long netSen) {
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(
                        jdbc().sql("SELECT status FROM payout").query(String.class).list())
                .containsExactly("WAITING"));
        app.clock.moveTo(protectionWindowEnd.minusSeconds(1));
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isZero();
        assertThat(transfers()).isEmpty();
        app.clock.moveTo(protectionWindowEnd);
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isEqualTo(1);
        assertThat(transfers()).hasSize(1);
        assertThat(transfers().get(0).body())
                .contains("\"accountReference\":\"acct_maybank\"")
                .contains("\"amountSen\":" + netSen);
    }

    @Test
    @Tag("CHANGE-4")
    @Tag("CHANGE-7")
    void theCustomerCancelsMoreThanADayBeforeTheJobAndGetsRm220BackAtOnceWithNothingForTheProvider() {
        String reservationId = aReservedJob();

        Response quote = app.homa.get("/reservations/" + reservationId + "/cancellation", app.aisyah());
        Response cancelled = app.homa.post("/reservations/" + reservationId + "/cancel", app.aisyah(), null);

        assertThat(quote.json().get("customerPaysSen").asLong()).isZero();
        assertThat(quote.json().get("customerRefundSen").asLong()).isEqualTo(22_000);
        assertThat(cancelled.status()).as(cancelled.body()).isEqualTo(200);
        assertThat(cancelled.json().get("customerPaysSen").asLong()).isZero();
        theRefundIsSentAtOnce(reservationId, 22_000);
        assertThat(jdbc().sql("SELECT count(*) FROM payout").query(Integer.class).single()).isZero();
    }

    @Test
    @Tag("CHANGE-5")
    @Tag("CHANGE-7")
    @Tag("PAID-3")
    void theCustomerCancelsOnFridayAt22AndPaysRm50GetsRm170BackAtOnceAndTheProviderGetsRm42Point25OnSunday() {
        String reservationId = aReservedJob();
        app.clock.moveTo(jobStart.minus(Duration.ofHours(12)));

        Response quote = app.homa.get("/reservations/" + reservationId + "/cancellation", app.aisyah());
        Response cancelled = app.homa.post("/reservations/" + reservationId + "/cancel", app.aisyah(), null);

        assertThat(quote.json().get("customerPaysSen").asLong()).isEqualTo(5_000);
        assertThat(cancelled.status()).as(cancelled.body()).isEqualTo(200);
        assertThat(cancelled.json().get("customerPaysSen").asLong()).isEqualTo(5_000);
        assertThat(cancelled.json().get("customerRefundSen").asLong()).isEqualTo(17_000);
        theRefundIsSentAtOnce(reservationId, 17_000);
        theFeeWaitsAndThenTheProviderIsPaid(4_225);
    }

    @Test
    @Tag("CHANGE-6")
    @Tag("CHANGE-7")
    @Tag("PAID-3")
    void theCustomerStopsTheJobAt1030AndPaysRm70GetsRm150BackAndTheProviderGetsRm59Point15OnSunday() {
        String reservationId = aReservedJob();
        app.clock.moveTo(jobStart.plus(Duration.ofMinutes(30)));

        Response cancelled = app.homa.post("/reservations/" + reservationId + "/cancel", app.aisyah(), null);

        assertThat(cancelled.status()).as(cancelled.body()).isEqualTo(200);
        assertThat(cancelled.json().get("customerPaysSen").asLong()).isEqualTo(7_000);
        assertThat(cancelled.json().get("customerRefundSen").asLong()).isEqualTo(15_000);
        theRefundIsSentAtOnce(reservationId, 15_000);
        theFeeWaitsAndThenTheProviderIsPaid(5_915);
    }

    @Test
    @Tag("HANDLE-2")
    @Tag("CHANGE-7")
    void theProviderCancelsOnFridayAt20AndTheCustomerGetsRm220BackWithNothingForTheProvider() {
        String reservationId = aReservedJob();
        app.clock.moveTo(jobStart.minus(Duration.ofHours(14)));

        Response cancelled = app.homa.post("/reservations/" + reservationId + "/provider-cancel", app.azman(), null);

        assertThat(cancelled.status()).as(cancelled.body()).isEqualTo(200);
        assertThat(cancelled.json().get("customerRefundSen").asLong()).isEqualTo(22_000);
        theRefundIsSentAtOnce(reservationId, 22_000);
        assertThat(jdbc().sql("SELECT count(*) FROM payout").query(Integer.class).single()).isZero();
        assertThat(jdbc().sql("SELECT end_cause FROM reservation").query(String.class).single())
                .isEqualTo("PROVIDER_CANCELLED");
    }

    @Test
    @Tag("CHANGE-4")
    void theTimeIsFreeAgainAfterTheCancellationSoTheCustomerCanReserveSaturdayAgain() {
        String reservationId = aReservedJob();
        app.homa.post("/reservations/" + reservationId + "/cancel", app.aisyah(), null);

        String again = aReservedJob();

        assertThat(again).isNotEqualTo(reservationId);
        assertThat(app.homa.get("/reservations/" + again, app.aisyah()).json().get("status").asString())
                .isEqualTo("Reserved");
    }

    @Test
    @Tag("SETUP-8")
    void theProviderMustCancelTheCustomersSaturdayReservationBeforeItCanClose() {
        String reservationId = aReservedJob();
        Eventually.within(Duration.ofSeconds(10), () -> {
            Response refused = app.homa.post("/provider/close", app.azman(), null);
            assertThat(refused.status()).isEqualTo(422);
            assertThat(refused.json().get("message").asString())
                    .isEqualTo("Cancel or finish your open reservations before you close your account. Open now: 1");
        });

        app.homa.post("/reservations/" + reservationId + "/provider-cancel", app.azman(), null);

        Eventually.within(Duration.ofSeconds(10), () ->
                assertThat(app.homa.post("/provider/close", app.azman(), null).status()).isEqualTo(204));
        assertThat(app.homa.get("/providers/" + kemasHome, null).status()).isEqualTo(404);
    }
}
