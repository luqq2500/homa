package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.reservation.usecase.port.in.RequestExpirer;
import com.homa.testsupport.RunningHoma.Response;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Slice 2's exit check, through the real HTTP API: Aisyah's Saturday reservation goes from Requested to Reserved, and
 * the races over the same Saturday time (RES-12), one checkout paid twice (RES-13), and an acceptance against a
 * withdrawal (CHANGE-3) each have one winner.
 */
class ReserveAndPayTest {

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
    private String kemasHome;

    @BeforeEach
    void kemasHomeIsLiveAndAisyahAndFaridAreCustomers() {
        app.homa.forgetEverything();
        kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());
        app.homa.post("/customer", app.farid(), HomaApp.aisyahRegisters());
    }

    private JdbcClient jdbc() {
        return app.homa.bean(JdbcClient.class);
    }

    private static String newReference(String kind) {
        return kind + "-" + UUID.randomUUID();
    }

    /** The customer starts a two-hour checkout at Kemas Home on Saturday from {@code start}. Its ID is the reservation's. */
    private String startCheckout(String customer, String start) {
        Response started = app.homa.post("/reservations/checkouts", customer, HomaApp.checkoutAt(kemasHome, saturday, start, 120));
        assertThat(started.status()).as(started.body()).isEqualTo(201);
        return started.json().get("checkoutId").asString();
    }

    private void openThePaymentPage(String customer, String checkoutId) {
        Response page = app.homa.post("/payments/checkouts/" + checkoutId, customer, null);
        assertThat(page.status()).as(page.body()).isEqualTo(200);
    }

    /** The customer pays and the payment provider confirms it. */
    private String pay(String customer, String checkoutId) {
        openThePaymentPage(customer, checkoutId);
        String reference = newReference("card");
        assertThat(app.paymentIsConfirmed(reference, checkoutId).status()).isEqualTo(204);
        return reference;
    }

    private String statusSeenBy(String token, String reservationId) {
        Response seen = app.homa.get("/reservations/" + reservationId, token);
        assertThat(seen.status()).as(seen.body()).isEqualTo(200);
        return seen.json().get("status").asString();
    }

    private String paymentStatus(String checkoutId) {
        return jdbc().sql("SELECT status FROM payment WHERE checkout_id = :id")
                .param("id", checkoutId)
                .query(String.class)
                .single();
    }

    private int reservations() {
        return jdbc().sql("SELECT count(*) FROM reservation").query(Integer.class).single();
    }

    /** Runs every call at the same moment, on its own thread, and gives what each answered. */
    private static <T> List<T> together(List<Callable<T>> calls) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(calls.size());
        try {
            CyclicBarrier ready = new CyclicBarrier(calls.size());
            List<Future<T>> futures = calls.stream()
                    .map(call -> pool.submit(() -> {
                        ready.await();
                        return call.call();
                    }))
                    .toList();
            List<T> answers = new ArrayList<>();
            for (Future<T> future : futures) {
                answers.add(future.get(60, TimeUnit.SECONDS));
            }
            return answers;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @Tag("RES-3")
    @Tag("RES-7")
    @Tag("RES-8")
    @Tag("RES-15")
    @Tag("PAID-1")
    void aisyahsSaturdayReservationGoesFromRequestedToReservedWhenKemasHomeAccepts() {
        Response started = app.homa.post(
                "/reservations/checkouts", app.aisyah(), HomaApp.checkoutAt(kemasHome, saturday, "10:00", 120));
        assertThat(started.status()).isEqualTo(201);
        String reservationId = started.json().get("checkoutId").asString();
        assertThat(started.json().get("totalSen").asLong()).isEqualTo(7000); // 25 x 2 hours x 1 helper + 20 travel

        Response page = app.homa.post("/payments/checkouts/" + reservationId, app.aisyah(), null);
        assertThat(page.status()).isEqualTo(200);
        assertThat(page.json().get("paymentUrl").asString()).isEqualTo("https://pay.example/checkout");
        assertThat(page.json().get("amountSen").asLong()).isEqualTo(7000);
        assertThat(app.homa.get("/reservations/" + reservationId, app.aisyah()).status()).isEqualTo(404);

        assertThat(app.paymentIsConfirmed(newReference("card"), reservationId).status()).isEqualTo(204);

        Response requested = app.homa.get("/reservations/" + reservationId, app.aisyah());
        assertThat(requested.json().get("status").asString()).isEqualTo("Requested");
        assertThat(requested.json().get("totalSen").asLong()).isEqualTo(7000);
        assertThat(requested.json().get("acceptanceDeadline").isNull()).isFalse();
        assertThat(paymentStatus(reservationId)).isEqualTo("HELD");

        Response accepted = app.homa.post("/reservations/" + reservationId + "/accept", app.azman(), null);
        assertThat(accepted.status()).isEqualTo(200);
        assertThat(accepted.json().get("status").asString()).isEqualTo("Reserved");
        assertThat(statusSeenBy(app.aisyah(), reservationId)).isEqualTo("Reserved");
        assertThat(statusSeenBy(app.azman(), reservationId)).isEqualTo("Reserved");
    }

    @Test
    @Tag("RES-14")
    void aReservationAtAnInstantProviderIsReservedTheMomentItIsPaid() {
        app.homa.put(
                "/provider/offering",
                app.azman(),
                HomaApp.kemasHomeOffering().replace("\"acceptancePolicy\": \"REQUEST\"", "\"acceptancePolicy\": \"INSTANT\""));
        String checkoutId = startCheckout(app.aisyah(), "10:00");

        pay(app.aisyah(), checkoutId);

        Response reserved = app.homa.get("/reservations/" + checkoutId, app.aisyah());
        assertThat(reserved.json().get("status").asString()).isEqualTo("Reserved");
        assertThat(reserved.json().get("acceptanceDeadline").isNull()).isTrue();
    }

    @Test
    @Tag("RES-12")
    @Tag("RES-10")
    void aSecondCustomerPayingForTheSameSaturdayTimeIsRefundedInFullAtOnce() {
        String aisyahsCheckout = startCheckout(app.aisyah(), "10:00");
        String faridsCheckout = startCheckout(app.farid(), "11:00");

        String aisyahsPayment = pay(app.aisyah(), aisyahsCheckout);
        String faridsPayment = pay(app.farid(), faridsCheckout);

        assertThat(statusSeenBy(app.aisyah(), aisyahsCheckout)).isEqualTo("Requested");
        assertThat(app.homa.get("/reservations/" + faridsCheckout, app.farid()).status()).isEqualTo(404);
        assertThat(paymentStatus(faridsCheckout)).isEqualTo("REFUNDED");
        assertThat(paymentStatus(aisyahsCheckout)).isEqualTo("HELD");
        assertThat(app.refundsOf(aisyahsPayment)).isZero();
        assertThat(app.refundsOf(faridsPayment)).isEqualTo(1);
    }

    @Test
    @Tag("RES-12")
    void whenTwoCustomersPayForTheSameSaturdayTimeTogetherOnlyOneWinsAndTheOtherIsRefunded() throws Exception {
        String aisyahsCheckout = startCheckout(app.aisyah(), "10:00");
        String faridsCheckout = startCheckout(app.farid(), "11:00");
        openThePaymentPage(app.aisyah(), aisyahsCheckout);
        openThePaymentPage(app.farid(), faridsCheckout);
        String aisyahsPayment = newReference("card");
        String faridsPayment = newReference("card");

        List<Response> answers = together(List.of(
                () -> app.paymentIsConfirmed(aisyahsPayment, aisyahsCheckout),
                () -> app.paymentIsConfirmed(faridsPayment, faridsCheckout)));

        assertThat(answers).extracting(Response::status).containsExactly(204, 204);
        assertThat(reservations()).isEqualTo(1);
        assertThat(app.refundsOf(aisyahsPayment) + app.refundsOf(faridsPayment)).isEqualTo(1);
        List<String> paymentStatuses = List.of(paymentStatus(aisyahsCheckout), paymentStatus(faridsCheckout));
        assertThat(paymentStatuses).containsExactlyInAnyOrder("HELD", "REFUNDED");
        String winner = paymentStatus(aisyahsCheckout).equals("HELD") ? aisyahsCheckout : faridsCheckout;
        assertThat(jdbc().sql("SELECT status FROM reservation WHERE id = :id")
                        .param("id", winner)
                        .query(String.class)
                        .single())
                .isEqualTo("REQUESTED");
    }

    @Test
    @Tag("RES-13")
    void aCheckoutPaidTwiceCountsTheFirstConfirmedPaymentAndRefundsTheOther() {
        String checkoutId = startCheckout(app.aisyah(), "10:00");
        openThePaymentPage(app.aisyah(), checkoutId);
        String card = newReference("card");
        String bank = newReference("bank");

        assertThat(app.paymentIsConfirmed(card, checkoutId).status()).isEqualTo(204);
        assertThat(app.paymentIsConfirmed(bank, checkoutId).status()).isEqualTo(204);

        assertThat(statusSeenBy(app.aisyah(), checkoutId)).isEqualTo("Requested");
        assertThat(reservations()).isEqualTo(1);
        assertThat(paymentStatus(checkoutId)).isEqualTo("HELD");
        assertThat(app.refundsOf(card)).isZero();
        assertThat(app.refundsOf(bank)).isEqualTo(1);
    }

    @Test
    @Tag("RES-13")
    void aConfirmationTheGatewaySendsAgainChangesNothing() {
        String checkoutId = startCheckout(app.aisyah(), "10:00");
        openThePaymentPage(app.aisyah(), checkoutId);
        String card = newReference("card");

        for (int attempt = 0; attempt < 3; attempt++) {
            assertThat(app.paymentIsConfirmed(card, checkoutId).status()).isEqualTo(204);
        }

        assertThat(statusSeenBy(app.aisyah(), checkoutId)).isEqualTo("Requested");
        assertThat(reservations()).isEqualTo(1);
        assertThat(app.refundsOf(card)).isZero();
    }

    @Test
    @Tag("RES-13")
    void whenOneCheckoutIsPaidTwiceTogetherOneCountsAndTheOtherIsRefundedOnce() throws Exception {
        String checkoutId = startCheckout(app.aisyah(), "10:00");
        openThePaymentPage(app.aisyah(), checkoutId);
        String card = newReference("card");
        String bank = newReference("bank");

        List<Response> answers = together(List.of(
                () -> app.paymentIsConfirmed(card, checkoutId), () -> app.paymentIsConfirmed(bank, checkoutId)));

        assertThat(answers).extracting(Response::status).containsExactly(204, 204);
        assertThat(reservations()).isEqualTo(1);
        assertThat(statusSeenBy(app.aisyah(), checkoutId)).isEqualTo("Requested");
        assertThat(paymentStatus(checkoutId)).isEqualTo("HELD");
        assertThat(app.refundsOf(card) + app.refundsOf(bank)).isEqualTo(1);
    }

    @Test
    @Tag("CHANGE-3")
    void whenKemasHomeAcceptsAndAisyahWithdrawsTogetherOnlyTheFirstRecordedHolds() throws Exception {
        String checkoutId = startCheckout(app.aisyah(), "10:00");
        String payment = pay(app.aisyah(), checkoutId);

        List<Response> answers = together(List.of(
                () -> app.homa.post("/reservations/" + checkoutId + "/accept", app.azman(), null),
                () -> app.homa.post("/reservations/" + checkoutId + "/withdraw", app.aisyah(), null)));

        Response accepting = answers.get(0);
        Response withdrawing = answers.get(1);
        assertThat(List.of(accepting.status(), withdrawing.status()))
                .as("one change is recorded and the other is turned away: %s | %s", accepting.body(), withdrawing.body())
                .containsAnyOf(200)
                .noneMatch(status -> status >= 500);
        assertThat(accepting.status() == 200 ^ withdrawing.status() == 200).isTrue();
        String finalStatus = statusSeenBy(app.aisyah(), checkoutId);
        if (accepting.status() == 200) {
            assertThat(finalStatus).isEqualTo("Reserved");
            assertThat(app.refundsOf(payment)).isZero();
        } else {
            assertThat(finalStatus).isEqualTo("Withdrawn");
            assertThat(withdrawing.json().get("customerRefundSen").asLong()).isEqualTo(7000);
            assertThat(app.refundsOf(payment)).isEqualTo(1);
        }
    }

    @Test
    @Tag("CHANGE-1")
    void aReservationCannotBeEditedAndTheWayToChangeItIsToWithdrawAndReserveAgain() {
        String checkoutId = startCheckout(app.aisyah(), "10:00");
        pay(app.aisyah(), checkoutId);

        assertThat(app.homa.put("/reservations/" + checkoutId, app.aisyah(), HomaApp.checkoutAt(kemasHome, saturday, "11:00", 180))
                        .status())
                .isEqualTo(405);
        assertThat(statusSeenBy(app.aisyah(), checkoutId)).isEqualTo("Requested");
    }

    @Test
    @Tag("CHANGE-2")
    void aisyahWithdrawsARequestedReservationAndIsRefundedInFullAndTheTimeIsFreeAgain() {
        String checkoutId = startCheckout(app.aisyah(), "10:00");
        String payment = pay(app.aisyah(), checkoutId);

        Response withdrawn = app.homa.post("/reservations/" + checkoutId + "/withdraw", app.aisyah(), null);

        assertThat(withdrawn.status()).isEqualTo(200);
        assertThat(withdrawn.json().get("status").asString()).isEqualTo("Withdrawn");
        assertThat(withdrawn.json().get("customerRefundSen").asLong()).isEqualTo(7000);
        assertThat(app.refundsOf(payment)).isEqualTo(1);
        assertThat(paymentStatus(checkoutId)).isEqualTo("REFUNDED");
        String faridsCheckout = startCheckout(app.farid(), "10:00");
        pay(app.farid(), faridsCheckout);
        assertThat(statusSeenBy(app.farid(), faridsCheckout)).isEqualTo("Requested");
    }

    @Test
    @Tag("HANDLE-1")
    void kemasHomeDeclinesARequestedReservationAndAisyahIsRefundedInFull() {
        String checkoutId = startCheckout(app.aisyah(), "10:00");
        String payment = pay(app.aisyah(), checkoutId);

        Response declined = app.homa.post("/reservations/" + checkoutId + "/decline", app.azman(), null);

        assertThat(declined.status()).isEqualTo(200);
        assertThat(declined.json().get("status").asString()).isEqualTo("Declined");
        assertThat(declined.json().get("customerRefundSen").asLong()).isEqualTo(7000);
        assertThat(statusSeenBy(app.aisyah(), checkoutId)).isEqualTo("Declined");
        assertThat(app.refundsOf(payment)).isEqualTo(1);
    }

    @Test
    @Tag("RES-17")
    @Tag("RES-16")
    void aRequestKemasHomeNeverAnswersExpiresAtItsDeadlineAndAisyahIsRefundedInFull() {
        String checkoutId = startCheckout(app.aisyah(), "10:00");
        String payment = pay(app.aisyah(), checkoutId);
        Instant deadline = Instant.parse(
                app.homa.get("/reservations/" + checkoutId, app.aisyah()).json().get("acceptanceDeadline").asString());
        Instant requestedAt = Instant.parse(
                app.homa.get("/reservations/" + checkoutId, app.aisyah()).json().get("requestedAt").asString());
        assertThat(Duration.between(requestedAt, deadline)).isEqualTo(Duration.ofHours(24));
        assertThat(app.homa.bean(RequestExpirer.class).expire()).isZero();

        jdbc().sql("UPDATE reservation SET acceptance_deadline = :past WHERE id = :id")
                .param("past", java.sql.Timestamp.from(Instant.now().minusSeconds(60)))
                .param("id", checkoutId)
                .update();
        int expired = app.homa.bean(RequestExpirer.class).expire();

        assertThat(expired).isEqualTo(1);
        assertThat(statusSeenBy(app.aisyah(), checkoutId)).isEqualTo("Expired");
        assertThat(app.refundsOf(payment)).isEqualTo(1);
        assertThat(paymentStatus(checkoutId)).isEqualTo("REFUNDED");
        assertThat(app.homa.post("/reservations/" + checkoutId + "/accept", app.azman(), null).status())
                .isEqualTo(422);
    }
}
