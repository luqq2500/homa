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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Rating Homa through the real HTTP API, after a job is marked Completed (RATE-1), and who can read what is said (RATE-2). */
class RateHomaTest {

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
    private String kemasHome;
    private String reservationId;

    @BeforeEach
    void aReservedJobExists() {
        app.homa.forgetEverything();
        app.payments.forgetReceived();
        kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-nurul\"}");
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());
        Response started = app.homa.post(
                "/reservations/checkouts",
                app.aisyah(),
                """
                {"providerId": "%s", "jobs": ["kitchen cleaning", "laundry folding"], "date": "%s", "startTime": "10:00",
                 "minutes": 240, "helpers": 2}"""
                        .formatted(kemasHome, saturday));
        reservationId = started.json().get("checkoutId").asString();
        app.homa.post("/payments/checkouts/" + reservationId, app.aisyah(), null);
        app.paymentIsConfirmed("card-" + reservationId, reservationId);
        app.homa.post("/reservations/" + reservationId + "/accept", app.azman(), null);
    }

    @AfterEach
    void theClockRunsOnTheRealTimeAgain() {
        app.clock.reset();
    }

    private void theJobIsMarkedCompleted() {
        app.clock.moveTo(jobEnd);
        assertThat(app.homa
                        .post("/reservations/" + reservationId + "/complete", app.azman(),
                                "{\"afterPhotos\": [\"photos/kitchen-after.jpg\"]}")
                        .status())
                .isEqualTo(200);
    }

    private Response rate(String token, int stars, String comment) {
        String words = comment == null ? "null" : "\"" + comment + "\"";
        return app.homa.post(
                "/reservations/" + reservationId + "/homa-rating", token,
                "{\"stars\": " + stars + ", \"comment\": " + words + "}");
    }

    private Response rateEventually(String token, int stars, String comment) {
        Response[] last = new Response[1];
        Eventually.within(Duration.ofSeconds(10), () -> {
            last[0] = rate(token, stars, comment);
            assertThat(last[0].status()).as(last[0].body()).isNotEqualTo(404);
        });
        return last[0];
    }

    @Test
    @Tag("RATE-1")
    @Tag("RATE-2")
    void theCustomerAndTheProviderRateHomaAndOnlyHomaStaffReadTheRatings() {
        theJobIsMarkedCompleted();

        Response byCustomer = rateEventually(app.aisyah(), 4, "Easy to reserve, but I wanted to see the helpers first.");
        Response byProvider = rate(app.azman(), 5, null);

        assertThat(byCustomer.status()).as(byCustomer.body()).isEqualTo(201);
        assertThat(byCustomer.json().get("party").asString()).isEqualTo("CUSTOMER");
        assertThat(byProvider.status()).as(byProvider.body()).isEqualTo(201);
        assertThat(rate(app.aisyah(), 5, "Again").status()).isEqualTo(422);

        String support = app.signIn.googleWithEmail("google-support", RunningHoma.SUPPORT_EMAIL);
        Response ratings = app.homa.get("/support/homa-ratings", support);
        assertThat(ratings.status()).as(ratings.body()).isEqualTo(200);
        assertThat(ratings.json().get("ratings")).hasSize(2);
        assertThat(ratings.body()).contains("Easy to reserve, but I wanted to see the helpers first.");
        assertThat(app.homa.get("/support/homa-ratings", app.azman()).status()).isEqualTo(403);
        assertThat(app.homa.get("/support/homa-ratings", app.aisyah()).status()).isEqualTo(403);
    }

    @Test
    @Tag("RATE-2")
    void onlyHomaStaffCanReadRatings() {
        theJobIsMarkedCompleted();
        rateEventually(app.aisyah(), 4, "Easy to reserve");
        String support = app.signIn.googleWithEmail("google-support", RunningHoma.SUPPORT_EMAIL);

        assertThat(app.homa.get("/support/homa-ratings", app.azman()).status()).isEqualTo(403);
        assertThat(app.homa.get("/support/homa-ratings", app.aisyah()).status()).isEqualTo(403);
        assertThat(app.homa.get("/support/homa-ratings", support).status()).isEqualTo(200);
    }

    @Test
    @Tag("RATE-1")
    void aReservationThatIsNotCompletedCannotBeRatedAndNeitherCanAStranger() {
        assertThat(rate(app.aisyah(), 4, null).status()).isEqualTo(404);

        theJobIsMarkedCompleted();
        rateEventually(app.aisyah(), 4, null);

        assertThat(rate(app.signIn.google("google-stranger"), 5, null).status()).isEqualTo(404);
        assertThat(rate(app.azman(), 6, null).status()).isEqualTo(422);
    }
}
