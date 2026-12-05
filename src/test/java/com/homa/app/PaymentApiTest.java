package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.testsupport.RunningHoma.Response;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What the Payment API answers to a customer paying, and to a payment confirmation that may not come from the provider. */
class PaymentApiTest {

    private static final String SIGNATURE = "X-Homa-Signature";
    private static final String CONFIRMATIONS = "/payments/confirmations";

    private static HomaApp app;

    @BeforeAll
    static void start() {
        app = new HomaApp();
    }

    @AfterAll
    static void stop() {
        app.close();
    }

    private String checkoutId;

    @BeforeEach
    void theCustomerHasStartedACheckoutAtTheProvider() {
        app.homa.forgetEverything();
        String kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());
        Response started = app.homa.post(
                "/reservations/checkouts",
                app.aisyah(),
                HomaApp.checkoutAt(kemasHome, HomaApp.nextSaturday(), "10:00", 120));
        checkoutId = started.json().get("checkoutId").asString();
    }

    private static String confirmation(String reference, String checkoutId) {
        return """
                {"paymentReference": "%s", "checkoutId": "%s", "confirmedAt": "%s"}"""
                .formatted(reference, checkoutId, Instant.now());
    }

    private int reservations() {
        return app.homa.bean(JdbcClient.class).sql("SELECT count(*) FROM reservation").query(Integer.class).single();
    }

    @Test
    @Tag("PAID-1")
    void theCustomerOpensThePaymentPageForTheAmountOfHerCheckout() {
        Response page = app.homa.post("/payments/checkouts/" + checkoutId, app.aisyah(), null);

        assertThat(page.status()).isEqualTo(200);
        assertThat(page.json().get("amountSen").asLong()).isEqualTo(7000);
        assertThat(page.json().get("paymentUrl").asString()).isEqualTo("https://pay.example/checkout");
        assertThat(app.payments.lastReceived().path()).isEqualTo("/payments/start");
        assertThat(app.payments.lastReceived().authorization()).isEqualTo("Bearer payments-key");
        assertThat(app.payments.lastReceived().body()).isEqualTo("{\"checkoutId\":\"" + checkoutId + "\",\"amountSen\":7000}");
    }

    @Test
    @Tag("RES-2")
    void aPersonWhoIsNotSignedInCannotOpenAPaymentPage() {
        assertThat(app.homa.post("/payments/checkouts/" + checkoutId, null, null).status()).isEqualTo(401);
    }

    @Test
    @Tag("PAID-1")
    void aCustomerCannotPayAnotherCustomersCheckout() {
        Response refused = app.homa.post("/payments/checkouts/" + checkoutId, app.farid(), null);

        assertThat(refused.status()).isEqualTo(404);
        assertThat(app.homa.post("/payments/checkouts/no-such-checkout", app.aisyah(), null).status()).isEqualTo(404);
    }

    @Test
    @Tag("PAID-1")
    void aCheckoutThatIsAlreadyPaidCannotBePaidAgain() {
        app.paymentIsConfirmed("card-1", checkoutId);

        Response refused = app.homa.post("/payments/checkouts/" + checkoutId, app.aisyah(), null);

        assertThat(refused.status()).isEqualTo(422);
    }

    @Test
    @Tag("PAID-1")
    void aPaymentGatewayThatIsDownTellsTheCustomerToTryAgainWithoutRevealingWhatWentWrong() {
        app.payments.answers("/payments/start", 500, "{\"detail\": \"database password is hunter2\"}");
        try {
            Response unavailable = app.homa.post("/payments/checkouts/" + checkoutId, app.aisyah(), null);

            assertThat(unavailable.status()).isEqualTo(502);
            assertThat(unavailable.body()).doesNotContain("hunter2").doesNotContain("database");
        } finally {
            app.payments.answers("/payments/start", 200, "{\"paymentUrl\": \"https://pay.example/checkout\"}");
        }
    }

    @Test
    @Tag("PAID-1")
    void aConfirmationSignedByThePaymentProviderIsAccepted() {
        Response accepted = app.paymentIsConfirmed("card-1", checkoutId);

        assertThat(accepted.status()).isEqualTo(204);
        assertThat(reservations()).isEqualTo(1);
    }

    @Test
    @Tag("PAID-1")
    void aConfirmationWithoutASignatureIsNotAcceptedAndNothingIsRecorded() {
        Response refused = app.homa.post(CONFIRMATIONS, null, confirmation("card-1", checkoutId));

        assertThat(refused.status()).isEqualTo(401);
        assertThat(reservations()).isZero();
    }

    @Test
    @Tag("PAID-1")
    void aConfirmationSignedWithAnotherSecretIsNotAccepted() {
        String body = confirmation("card-1", checkoutId);
        String forged = HomaApp.sign(body).replace('a', 'b').replace('0', '1');

        assertThat(app.homa.post(CONFIRMATIONS, SIGNATURE, "sha256=" + forged, body).status()).isEqualTo(401);
        assertThat(reservations()).isZero();
    }

    @Test
    @Tag("PAID-1")
    void aSignatureThatIsNotHexOrNotInTheAgreedFormIsNotAccepted() {
        String body = confirmation("card-1", checkoutId);

        assertThat(app.homa.post(CONFIRMATIONS, SIGNATURE, "sha256=not-hex", body).status()).isEqualTo(401);
        assertThat(app.homa.post(CONFIRMATIONS, SIGNATURE, HomaApp.sign(body), body).status()).isEqualTo(401);
        assertThat(app.homa.post(CONFIRMATIONS, SIGNATURE, "sha256=", body).status()).isEqualTo(401);
        assertThat(reservations()).isZero();
    }

    @Test
    @Tag("PAID-1")
    void aConfirmationChangedAfterItWasSignedIsNotAccepted() {
        String signedFor = confirmation("card-1", checkoutId);
        String sent = confirmation("card-1", "another-checkout");

        assertThat(app.homa.post(CONFIRMATIONS, SIGNATURE, "sha256=" + HomaApp.sign(signedFor), sent).status())
                .isEqualTo(401);
        assertThat(reservations()).isZero();
    }

    @Test
    @Tag("PAID-1")
    void aSignedConfirmationThatIsNotWhatHomaExpectsIsRefused() {
        String notJson = "not json";
        String noReference = "{\"checkoutId\": \"" + checkoutId + "\", \"confirmedAt\": \"" + Instant.now() + "\"}";

        assertThat(app.homa.post(CONFIRMATIONS, SIGNATURE, "sha256=" + HomaApp.sign(notJson), notJson).status())
                .isEqualTo(400);
        assertThat(app.homa.post(CONFIRMATIONS, SIGNATURE, "sha256=" + HomaApp.sign(noReference), noReference).status())
                .isEqualTo(400);
        assertThat(reservations()).isZero();
    }

    @Test
    @Tag("PAID-1")
    void aSignedConfirmationForACheckoutThatWasNeverStartedIsNotFound() {
        assertThat(app.paymentIsConfirmed("card-1", "no-such-checkout").status()).isEqualTo(404);
    }

    @Test
    @Tag("RES-8")
    void theReservationIsRequestedOnceTheConfirmationIsAccepted() {
        LocalDate saturday = HomaApp.nextSaturday();
        app.paymentIsConfirmed("card-1", checkoutId);

        Response requested = app.homa.get("/reservations/" + checkoutId, app.aisyah());

        assertThat(requested.json().get("status").asString()).isEqualTo("Requested");
        assertThat(requested.json().get("jobStart").asString()).startsWith(saturday.toString().substring(0, 4));
    }
}
