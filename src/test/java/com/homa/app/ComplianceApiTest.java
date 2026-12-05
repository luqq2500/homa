package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.testsupport.Eventually;
import com.homa.testsupport.RunningHoma;
import com.homa.testsupport.RunningHoma.Response;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Compliance through the real HTTP API: a customer's data request is answered by Support from one export endpoint, and
 * deleting a customer clears what the contexts hold about them while the payment records stay.
 */
class ComplianceApiTest {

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
    private final Instant jobEnd = HomaApp.jobEnd(saturday, "14:00");
    private String support;
    private String customerId;
    private String reservationId;

    @BeforeEach
    void aCompletedJobWithARatingAndAMessageExists() {
        app.homa.forgetEverything();
        app.payments.forgetReceived();
        support = app.signIn.googleWithEmail("google-support", RunningHoma.SUPPORT_EMAIL);
        String kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-nurul\"}");
        customerId = app.homa
                .post("/customer", app.aisyah(), HomaApp.aisyahRegisters())
                .json()
                .get("customerId")
                .asString();
        reservationId = app.homa
                .post(
                        "/reservations/checkouts",
                        app.aisyah(),
                        """
                        {"providerId": "%s", "jobs": ["kitchen cleaning", "laundry folding"], "date": "%s",
                         "startTime": "10:00", "minutes": 240, "helpers": 2}"""
                                .formatted(kemasHome, saturday))
                .json()
                .get("checkoutId")
                .asString();
        app.homa.post("/payments/checkouts/" + reservationId, app.aisyah(), null);
        app.paymentIsConfirmed("card-" + reservationId, reservationId);
        app.homa.post("/reservations/" + reservationId + "/accept", app.azman(), null);
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(app.homa
                        .post("/chats/" + reservationId + "/messages", app.aisyah(), "{\"text\": \"The gate code is 1234\"}")
                        .status())
                .isEqualTo(201));
        app.clock.moveTo(jobEnd);
        app.homa.post(
                "/reservations/" + reservationId + "/complete",
                app.azman(),
                "{\"afterPhotos\": [\"photos/kitchen-after.jpg\"]}");
        Eventually.within(Duration.ofSeconds(10), () -> assertThat(app.homa
                        .post("/reservations/" + reservationId + "/homa-rating", app.aisyah(),
                                "{\"stars\": 4, \"comment\": \"Easy to reserve\"}")
                        .status())
                .isEqualTo(201));
    }

    @AfterEach
    void theClockRunsOnTheRealTimeAgain() {
        app.clock.reset();
    }

    private JdbcClient jdbc() {
        return app.homa.bean(JdbcClient.class);
    }

    private int count(String sql) {
        return jdbc().sql(sql).query(Integer.class).single();
    }

    @Test
    void dataExportCollectsEveryContextsPersonalData() {
        Response export = app.homa.get("/support/customers/" + customerId + "/personal-data", support);

        assertThat(export.status()).as(export.body()).isEqualTo(200);
        assertThat(export.json().get("customer").get("profile").get("address").asString()).isEqualTo("12 Jalan Salak 3");
        assertThat(export.json().get("reservation").get("reservations").get(0).get("reservationId").asString())
                .isEqualTo(reservationId);
        assertThat(export.json().get("chat").get("chats").get(0).get("messages").get(0).get("text").asString())
                .isEqualTo("The gate code is 1234");
        assertThat(export.json().get("support").get("reservations").get(0).get("reservationId").asString())
                .isEqualTo(reservationId);
        assertThat(export.json().get("feedback").get("ratings").get(0).get("comment").asString())
                .isEqualTo("Easy to reserve");
        assertThat(export.json().get("payment").get("payments").get(0).get("checkoutId").asString())
                .isEqualTo(reservationId);
    }

    @Test
    void onlyHomaStaffCanExportOrDeleteACustomersData() {
        assertThat(app.homa.get("/support/customers/" + customerId + "/personal-data", app.aisyah()).status())
                .isEqualTo(403);
        assertThat(app.homa.delete("/support/customers/" + customerId, app.aisyah()).status()).isEqualTo(403);
        assertThat(app.homa.get("/support/customers/" + customerId + "/personal-data", null).status())
                .isEqualTo(401);
        assertThat(app.homa.get("/support/customers/nobody/personal-data", support).status()).isEqualTo(404);
        assertThat(app.homa.delete("/support/customers/nobody", support).status()).isEqualTo(404);
    }

    @Test
    void customerDeletionKeepsPaymentRecords() {
        int ledgerLines = count("SELECT count(*) FROM ledger_entry");
        assertThat(ledgerLines).isPositive();

        app.clock.moveTo(jobEnd.plus(Duration.ofDays(2)));

        Response deleted = app.homa.delete("/support/customers/" + customerId, support);

        assertThat(deleted.status()).as(deleted.body()).isEqualTo(204);
        assertThat(count("SELECT count(*) FROM customer WHERE id = '" + customerId + "'")).isZero();
        Eventually.within(Duration.ofSeconds(10), () -> {
            assertThat(count("SELECT count(*) FROM checkout WHERE address <> 'Removed'")).isZero();
            assertThat(count("SELECT count(*) FROM chat_message")).isZero();
            assertThat(count("SELECT count(*) FROM feedback_homa_rating WHERE comment IS NOT NULL")).isZero();
            assertThat(count("SELECT count(*) FROM feedback_completed_reservation WHERE customer_account IS NOT NULL"))
                    .isZero();
        });
        assertThat(count("SELECT count(*) FROM payment")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM ledger_entry")).isEqualTo(ledgerLines);
    }

    @Test
    void anyoneCanReadThePrivacyNoticeInMalayAndEnglish() {
        Response notice = app.homa.get("/privacy-notice", null);

        assertThat(notice.status()).isEqualTo(200);
        assertThat(notice.json().get("version").asString()).isNotBlank();
        assertThat(notice.json().get("malay").asString()).isNotBlank();
        assertThat(notice.json().get("english").asString()).isNotBlank();
    }
}
