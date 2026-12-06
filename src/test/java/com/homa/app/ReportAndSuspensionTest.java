package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.payment.usecase.port.in.PayoutReleaser;
import com.homa.testsupport.Eventually;
import com.homa.testsupport.RunningHoma;
import com.homa.testsupport.RunningHoma.Response;
import com.homa.testsupport.TestMedia;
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
 * Slice 6's exit check, through the real HTTP API and the clock moved to the days it happens on: a payout waits on an open
 * report, and a no-show after the job was marked Completed refunds the whole RM220. Aisyah's RM220 job is Saturday 10:00
 * to 14:00 with two helpers, and its Protection Window ends on Sunday at 14:00.
 */
class ReportAndSuspensionTest {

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
    private final Instant jobEnd = HomaApp.jobEnd(saturday, "14:00");
    private final Instant protectionWindowEnd = HomaApp.jobEnd(saturday.plusDays(1), "14:00");
    private String kemasHome;
    private String support;

    @BeforeEach
    void theProviderHasTwoHelpersAndACustomerExists() {
        app.homa.forgetEverything();
        app.payments.forgetReceived();
        kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-nurul\"}");
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());
        support = app.signIn.googleWithEmail("google-support", RunningHoma.SUPPORT_EMAIL);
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

    private void azmanCompletesTheJob(String reservationId) {
        app.clock.moveTo(jobEnd);
        Response completed = app.azmanCompletesTheJob(reservationId);
        assertThat(completed.status()).as(completed.body()).isEqualTo(200);
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(
                        jdbc().sql("SELECT status FROM payout").query(String.class).list())
                .containsExactly("WAITING"));
    }

    private String aReportIsFiled(String account, String reservationId, String body) {
        Response filed = app.homa.post("/reservations/" + reservationId + "/reports", account, body);
        assertThat(filed.status()).as(filed.body()).isEqualTo(201);
        assertThat(filed.json().get("status").asString()).isEqualTo("OPEN");
        return filed.json().get("reportId").asString();
    }

    private int openReportsOnThePayout() {
        return jdbc().sql("SELECT open_reports FROM payout").query(Integer.class).single();
    }

    private static List<Received> requests(String path) {
        return app.payments.received().stream().filter(request -> request.path().equals(path)).toList();
    }

    private void theRefundIsSentAtOnce(String reservationId, long amountSen) {
        Eventually.within(Duration.ofSeconds(10), () -> {
            List<Received> refunds = requests("/payments/refund").stream()
                    .filter(request -> request.body().contains("\"card-" + reservationId + "\""))
                    .toList();
            assertThat(refunds).hasSize(1);
            assertThat(refunds.get(0).body()).contains("\"amountSen\":" + amountSen);
        });
    }

    private String statusOf(String reservationId) {
        return app.homa.get("/reservations/" + reservationId, app.aisyah()).json().get("status").asString();
    }

    @Test
    @Tag("REPORT-1")
    @Tag("REPORT-7")
    @Tag("PAID-2")
    void anOpenReportHoldsThePayoutAndANoShowAfterCompletedRefundsRm220() {
        String reservationId = aReservedJob();
        azmanCompletesTheJob(reservationId);
        app.clock.moveTo(protectionWindowEnd.minus(Duration.ofHours(4)));

        String reportId = aReportIsFiled(
                app.aisyah(), reservationId, "{\"category\": \"PROVIDER_NO_SHOW\", \"description\": \"Nobody came\"}");
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(openReportsOnThePayout()).isEqualTo(1));
        app.clock.moveTo(protectionWindowEnd.minusSeconds(1));
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isZero();

        Response confirmed = app.homa.post("/support/reports/" + reportId + "/no-show", support, null);

        assertThat(confirmed.status()).as(confirmed.body()).isEqualTo(200);
        assertThat(confirmed.json().get("noShow").asString()).isEqualTo("PROVIDER");
        theRefundIsSentAtOnce(reservationId, 22_000);
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(statusOf(reservationId)).isEqualTo("Cancelled"));
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(
                        jdbc().sql("SELECT status FROM payout").query(String.class).list())
                .containsExactly("CANCELLED"));
        app.clock.moveTo(protectionWindowEnd);
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isZero();
        assertThat(requests("/payments/transfer")).isEmpty();
        assertThat(app.homa.get("/support/providers/" + kemasHome, support).json().get("noShows").asInt()).isEqualTo(1);
    }

    @Test
    @Tag("REPORT-9")
    @Tag("PAID-2")
    @Tag("PAID-4")
    void aReportAboutADamagedVaseHoldsThePayoutUntilSupportResolvesItAndNothingIsRefunded() {
        String reservationId = aReservedJob();
        app.clock.moveTo(jobStart.plus(Duration.ofHours(2)));
        String reportId = aReportIsFiled(
                app.aisyah(),
                reservationId,
                "{\"category\": \"PROPERTY_DAMAGE\", \"description\": \"A vase was cracked\", \"photo\": \""
                        + app.uploadsAPhoto("/reservations/" + reservationId + "/report-photos", app.aisyah())
                        + "\"}");
        azmanCompletesTheJob(reservationId);
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(openReportsOnThePayout()).isEqualTo(1));
        app.clock.moveTo(protectionWindowEnd);
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isZero();

        Response answered = app.homa.post(
                "/reports/" + reportId + "/answers", app.azman(), "{\"text\": \"It was cracked before we came\"}");
        Response resolved = app.homa.post(
                "/support/reports/" + reportId + "/resolution",
                support,
                "{\"resolution\": \"Helped both sides agree on the vase\"}");

        assertThat(answered.status()).as(answered.body()).isEqualTo(201);
        assertThat(resolved.status()).as(resolved.body()).isEqualTo(200);
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(openReportsOnThePayout()).isZero());
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isEqualTo(1);
        assertThat(requests("/payments/transfer")).hasSize(1);
        assertThat(requests("/payments/transfer").get(0).body()).contains("\"amountSen\":18590");
        assertThat(requests("/payments/refund")).isEmpty();
        assertThat(statusOf(reservationId)).isEqualTo("Completed");
    }

    @Test
    @Tag("REPORT-3")
    void onlyThePartiesAreGivenAPlaceToUploadAReportPhotoAndAPhotoNeverSentIsRefused() {
        String reservationId = aReservedJob();
        app.clock.moveTo(jobStart.plus(Duration.ofMinutes(10)));
        String path = "/reservations/" + reservationId + "/report-photos";
        String body = "{\"contentType\": \"image/jpeg\", \"sizeBytes\": 2048}";

        Response forCustomer = app.homa.post(path, app.aisyah(), body);
        Response forStranger = app.homa.post(path, app.farid(), body);
        Response notAPhoto = app.homa.post(path, app.azman(), "{\"contentType\": \"application/pdf\", \"sizeBytes\": 2048}");
        Response unsent = app.homa.post(
                "/reservations/" + reservationId + "/reports",
                app.aisyah(),
                "{\"category\": \"OTHER\", \"description\": \"Vase cracked\", \"photo\": \""
                        + forCustomer.json().get("key").asString() + "\"}");
        Response made = app.homa.post(
                "/reservations/" + reservationId + "/reports",
                app.aisyah(),
                "{\"category\": \"OTHER\", \"description\": \"Vase cracked\", \"photo\": \"photos/made-up.jpg\"}");

        assertThat(forCustomer.status()).isEqualTo(201);
        assertThat(forStranger.status()).isEqualTo(404);
        assertThat(notAPhoto.status()).isEqualTo(400);
        assertThat(unsent.status()).isEqualTo(422);
        assertThat(made.status()).isEqualTo(422);
        assertThat(jdbc().sql("SELECT count(*) FROM report").query(Integer.class).single()).isZero();
    }

    @Test
    @Tag("REPORT-8")
    @Tag("PAID-3")
    void aConfirmedCustomerNoShowPaysTheProviderRm70AndRefundsRm150() {
        String reservationId = aReservedJob();
        app.clock.moveTo(jobStart.plus(Duration.ofMinutes(10)));
        String reportId = aReportIsFiled(
                app.azman(),
                reservationId,
                """
                {"category": "CUSTOMER_NO_SHOW", "description": "Nobody answered the door",
                 "photo": "%s", "latitude": 3.05, "longitude": 101.78}"""
                        .formatted(app.uploadsAPhoto("/reservations/" + reservationId + "/report-photos", app.azman())));

        Response confirmed = app.homa.post("/support/reports/" + reportId + "/no-show", support, null);

        assertThat(confirmed.json().get("noShow").asString()).isEqualTo("CUSTOMER");
        theRefundIsSentAtOnce(reservationId, 15_000);
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(statusOf(reservationId)).isEqualTo("Cancelled"));
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(
                        jdbc().sql("SELECT status FROM payout").query(String.class).list())
                .containsExactly("WAITING"));
        app.clock.moveTo(protectionWindowEnd);
        assertThat(app.homa.bean(PayoutReleaser.class).release()).isEqualTo(1);
        assertThat(requests("/payments/transfer").get(0).body()).contains("\"amountSen\":5915");
    }

    @Test
    @Tag("REPORT-10")
    @Tag("REPORT-11")
    void suspendingTheProviderCancelsItsReservationWithAFullRefundAndLiftingItMakesItReservableAgain() {
        String reservationId = aReservedJob();

        Response suspended = app.homa.put(
                "/support/providers/" + kemasHome + "/suspension", support, "{\"reason\": \"Two no-shows in a month\"}");
        Response again = app.homa.put("/support/providers/" + kemasHome + "/suspension", support, "{\"reason\": \"Again\"}");

        assertThat(suspended.status()).as(suspended.body()).isEqualTo(200);
        assertThat(again.status()).isEqualTo(409);
        theRefundIsSentAtOnce(reservationId, 22_000);
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(statusOf(reservationId)).isEqualTo("Cancelled"));
        assertThat(app.homa.get("/support/providers/" + kemasHome, support).json().get("suspended").asBoolean()).isTrue();
        assertThat(jdbc().sql("SELECT suspended FROM provider").query(Boolean.class).single()).isTrue();
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(startCheckoutStatus()).isEqualTo(422));

        Response lifted = app.homa.delete("/support/providers/" + kemasHome + "/suspension", support);

        assertThat(lifted.status()).as(lifted.body()).isEqualTo(200);
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(startCheckoutStatus()).isEqualTo(201));
        assertThat(app.homa.get("/support/providers/" + kemasHome, support).json().get("cancellations").asInt()).isZero();
        assertThat(app.homa.delete("/support/providers/" + kemasHome + "/suspension", support).status()).isEqualTo(404);
    }

    private int startCheckoutStatus() {
        return app.homa
                .post("/reservations/checkouts", app.aisyah(), HomaApp.checkoutAt(kemasHome, saturday, "15:00", 60))
                .status();
    }

    @Test
    @Tag("HANDLE-2")
    @Tag("REPORT-10")
    void supportSeesTheProvidersCancellationBeforeDecidingOnASuspension() {
        String reservationId = aReservedJob();
        assertThat(app.homa.post("/reservations/" + reservationId + "/provider-cancel", app.azman(), null).status())
                .isEqualTo(200);

        Eventually.within(Duration.ofSeconds(10), () -> {
            Response review = app.homa.get("/support/providers/" + kemasHome, support);
            assertThat(review.json().get("cancellations").asInt()).isEqualTo(1);
            assertThat(review.json().get("incidents").get(0).get("reservationId").asString()).isEqualTo(reservationId);
        });
    }

    @Test
    @Tag("HANDLE-5")
    void supportCanReadCompletionPhotosAsEvidence() {
        String reservationId = aReservedJob();
        azmanCompletesTheJob(reservationId);

        Response photos = app.homa.get("/support/reservations/" + reservationId + "/completion-photos", support);

        assertThat(photos.status()).as(photos.body()).isEqualTo(200);
        assertThat(photos.json().get("afterPhotos").get(0).asString())
                .contains("/" + TestMedia.BUCKET + "/reservation/" + reservationId + "/")
                .contains("X-Amz-Signature");
        assertThat(app.homa.get("/support/reservations/" + reservationId + "/completion-photos", app.aisyah()).status())
                .isEqualTo(403);
        assertThat(app.homa.get("/support/reservations/nothing/completion-photos", support).status()).isEqualTo(404);
    }

    @Test
    @Tag("REPORT-2")
    void onlyThePartiesFileAReportAndOnlySupportDecides() {
        String reservationId = aReservedJob();
        app.clock.moveTo(jobStart.plus(Duration.ofMinutes(10)));
        String body = "{\"category\": \"OTHER\", \"description\": \"Something happened\"}";

        assertThat(app.homa.post("/reservations/" + reservationId + "/reports", app.farid(), body).status())
                .isEqualTo(404);
        assertThat(app.homa.post("/reservations/" + reservationId + "/reports", null, body).status()).isEqualTo(401);
        String reportId = aReportIsFiled(app.aisyah(), reservationId, body);
        assertThat(app.homa.post("/support/reports/" + reportId + "/resolution", app.aisyah(), "{\"resolution\": \"Done\"}")
                        .status())
                .isEqualTo(403);
        assertThat(app.homa.post("/support/reports/" + reportId + "/no-show", support, null).status()).isEqualTo(422);
        assertThat(app.homa.post("/reports/" + reportId + "/answers", app.aisyah(), "{\"text\": \"Me again\"}").status())
                .isEqualTo(422);
        assertThat(app.homa.post("/reports/" + reportId + "/answers", app.farid(), "{\"text\": \"Hello\"}").status())
                .isEqualTo(404);
    }
}
