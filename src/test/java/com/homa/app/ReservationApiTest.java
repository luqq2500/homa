package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.testsupport.RunningHoma;
import com.homa.testsupport.RunningHoma.Response;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** What the Reservation API answers to a customer and a provider, signed in or not, and to a request that breaks a rule. */
class ReservationApiTest {

    private static final String ANYONE = null;
    private static final String PHOTOS = "{\"afterPhotos\": [\"photos/kitchen-after.jpg\"]}";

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
    void theProviderIsLiveAndACustomerExists() {
        app.homa.forgetEverything();
        kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());
    }

    @AfterEach
    void theClockRunsOnTheRealTimeAgain() {
        app.clock.reset();
    }

    private static String message(Response response) {
        return response.json().get("message").asString();
    }

    private Response checkout(String token, String json) {
        return app.homa.post("/reservations/checkouts", token, json);
    }

    private String aRequestedReservation() {
        Response started = checkout(app.aisyah(), HomaApp.checkoutAt(kemasHome, saturday, "10:00", 120));
        String checkoutId = started.json().get("checkoutId").asString();
        app.homa.post("/payments/checkouts/" + checkoutId, app.aisyah(), null);
        app.paymentIsConfirmed("card-" + checkoutId, checkoutId);
        return checkoutId;
    }

    @Test
    @Tag("RES-2")
    void aPersonWhoIsNotSignedInCannotUseAnyReservationEndpoint() {
        String reservation = "/reservations/any";

        assertThat(checkout(ANYONE, HomaApp.checkoutAt(kemasHome, saturday, "10:00", 120)).status()).isEqualTo(401);
        assertThat(app.homa.get(reservation, ANYONE).status()).isEqualTo(401);
        assertThat(app.homa.post(reservation + "/accept", ANYONE, null).status()).isEqualTo(401);
        assertThat(app.homa.post(reservation + "/decline", ANYONE, null).status()).isEqualTo(401);
        assertThat(app.homa.post(reservation + "/withdraw", ANYONE, null).status()).isEqualTo(401);
        assertThat(app.homa.post(reservation + "/complete", ANYONE, PHOTOS).status()).isEqualTo(401);
        assertThat(app.homa.get(reservation + "/cancellation", ANYONE).status()).isEqualTo(401);
        assertThat(app.homa.post(reservation + "/cancel", ANYONE, null).status()).isEqualTo(401);
        assertThat(app.homa.post(reservation + "/provider-cancel", ANYONE, null).status()).isEqualTo(401);
    }

    @Test
    @Tag("RES-1")
    void aPersonWhoNeverRegisteredAsACustomerCannotStartACheckout() {
        Response refused = checkout(app.farid(), HomaApp.checkoutAt(kemasHome, saturday, "10:00", 120));

        assertThat(refused.status()).isEqualTo(403);
        assertThat(message(refused)).isEqualTo("Register as a customer before you reserve");
    }

    @Test
    @Tag("FIND-1")
    void aProviderThatDoesNotExistIsNotFound() {
        Response refused = checkout(app.aisyah(), HomaApp.checkoutAt("no-such-provider", saturday, "10:00", 120));

        assertThat(refused.status()).isEqualTo(404);
    }

    @Test
    @Tag("FIND-1")
    void aProviderThatIsNotReservableYetCannotBeReserved() {
        app.homa.forgetEverything();
        String stillOpening = app.openKemasHome();
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());

        Response refused = checkout(app.aisyah(), HomaApp.checkoutAt(stillOpening, saturday, "10:00", 120));

        assertThat(refused.status()).isEqualTo(422);
        assertThat(message(refused)).isEqualTo("This provider cannot be reserved right now");
    }

    @Test
    @Tag("FIND-1")
    void aProviderThatDoesNotServeTheCustomersCityCannotBeReserved() {
        String farid = app.farid();
        app.homa.post("/customer", farid, HomaApp.aisyahRegisters().replace("Salak Tinggi", "Shah Alam"));

        Response refused = checkout(farid, HomaApp.checkoutAt(kemasHome, saturday, "10:00", 120));

        assertThat(refused.status()).isEqualTo(422);
        assertThat(message(refused)).isEqualTo("This provider does not serve Shah Alam");
    }

    @Test
    @Tag("RES-3")
    void aCheckoutWithoutADateOrAStartTimeOrAnyJobIsRefused() {
        String noDate = """
                {"providerId": "%s", "jobs": ["kitchen cleaning"], "startTime": "10:00", "minutes": 120, "helpers": 1}"""
                .formatted(kemasHome);
        String noJobs = """
                {"providerId": "%s", "jobs": [], "date": "%s", "startTime": "10:00", "minutes": 120, "helpers": 1}"""
                .formatted(kemasHome, saturday);
        String aJobTheProviderDoesNotOffer = """
                {"providerId": "%s", "jobs": ["window cleaning"], "date": "%s", "startTime": "10:00", "minutes": 120,
                 "helpers": 1}""".formatted(kemasHome, saturday);

        assertThat(checkout(app.aisyah(), noDate).status()).isEqualTo(400);
        Response none = checkout(app.aisyah(), noJobs);
        assertThat(none.status()).isEqualTo(422);
        assertThat(message(none)).isEqualTo("Choose at least one job");
        Response notOffered = checkout(app.aisyah(), aJobTheProviderDoesNotOffer);
        assertThat(notOffered.status()).isEqualTo(422);
        assertThat(message(notOffered)).isEqualTo("This provider does not offer window cleaning");
    }

    @Test
    @Tag("RES-3")
    void aCheckoutThatIsNotJsonIsRefused() {
        assertThat(checkout(app.aisyah(), "not json").status()).isEqualTo(400);
    }

    @Test
    @Tag("RES-4")
    void aJobOnADayTheProviderDoesNotWorkOrAfterItsHoursIsRefused() {
        Response onAMonday = checkout(app.aisyah(), HomaApp.checkoutAt(kemasHome, saturday.plusDays(2), "10:00", 120));
        Response afterHours = checkout(app.aisyah(), HomaApp.checkoutAt(kemasHome, saturday, "16:00", 120));

        assertThat(onAMonday.status()).isEqualTo(409);
        assertThat(message(onAMonday)).isEqualTo("The provider does not work at that time");
        assertThat(afterHours.status()).isEqualTo(409);
        assertThat(message(afterHours)).isEqualTo("The provider does not work at that time");
    }

    @Test
    @Tag("RES-10")
    void aCheckoutForTimeTheProviderAlreadyHoldsIsRefusedUntilThatTimeIsFreeAgain() {
        String reservationId = aRequestedReservation();
        app.homa.post("/customer", app.farid(), HomaApp.aisyahRegisters());
        String overlapping = HomaApp.checkoutAt(kemasHome, saturday, "11:00", 120);

        Response refused = checkout(app.farid(), overlapping);
        assertThat(refused.status()).isEqualTo(409);
        assertThat(message(refused)).isEqualTo("The provider already has a reservation at that time");

        app.homa.post("/reservations/" + reservationId + "/decline", app.azman(), null);
        assertThat(checkout(app.farid(), overlapping).status()).isEqualTo(201);
    }

    @Test
    @Tag("RES-6")
    void aJobThatIsNotAWholeNumberOfQuarterHoursOrIsTooShortIsRefused() {
        Response ragged = checkout(app.aisyah(), HomaApp.checkoutAt(kemasHome, saturday, "10:00", 130));
        Response tooShort = checkout(app.aisyah(), HomaApp.checkoutAt(kemasHome, saturday, "10:00", 45));

        assertThat(ragged.status()).isEqualTo(422);
        assertThat(message(ragged)).isEqualTo("A reservation lasts a whole number of 15-minute steps");
        assertThat(tooShort.status()).isEqualTo(422);
    }

    @Test
    @Tag("RES-18")
    void moreHelpersThanTheProviderHasActiveIsRefused() {
        String fiveHelpers = """
                {"providerId": "%s", "jobs": ["kitchen cleaning"], "date": "%s", "startTime": "10:00", "minutes": 120,
                 "helpers": 5}""".formatted(kemasHome, saturday);

        Response refused = checkout(app.aisyah(), fiveHelpers);

        assertThat(refused.status()).isEqualTo(422);
        assertThat(message(refused)).startsWith("The most helpers this provider can send is");
    }

    @Test
    @Tag("RES-9")
    void theReservationShowsWhatTheCustomerSawAtCheckout() {
        String reservationId = aRequestedReservation();

        Response seen = app.homa.get("/reservations/" + reservationId, app.aisyah());

        assertThat(seen.status()).isEqualTo(200);
        assertThat(seen.json().get("reservationId").asString()).isEqualTo(reservationId);
        assertThat(seen.json().get("providerId").asString()).isEqualTo(kemasHome);
        assertThat(seen.json().get("jobs")).extracting(job -> job.asString()).containsExactly("kitchen cleaning");
        assertThat(seen.json().get("helpers").asInt()).isEqualTo(1);
        assertThat(seen.json().get("address").asString()).isEqualTo("12 Jalan Salak 3");
        assertThat(seen.json().get("city").asString()).isEqualTo("Salak Tinggi");
        assertThat(seen.json().get("arrivalNote").asString()).isEqualTo("Guardhouse: say unit B-12-3");
        assertThat(seen.json().get("totalSen").asLong()).isEqualTo(7000);
    }

    @Test
    @Tag("RES-8")
    void onlyTheCustomerAndTheProviderOfAReservationCanSeeIt() {
        String reservationId = aRequestedReservation();
        app.homa.post("/customer", app.farid(), HomaApp.aisyahRegisters());

        assertThat(app.homa.get("/reservations/" + reservationId, app.aisyah()).status()).isEqualTo(200);
        assertThat(app.homa.get("/reservations/" + reservationId, app.azman()).status()).isEqualTo(200);
        assertThat(app.homa.get("/reservations/" + reservationId, app.farid()).status()).isEqualTo(404);
        assertThat(app.homa.get("/reservations/" + reservationId, app.zainab()).status()).isEqualTo(404);
        assertThat(app.homa.get("/reservations/no-such-reservation", app.aisyah()).status()).isEqualTo(404);
    }

    @Test
    @Tag("RES-15")
    @Tag("CHANGE-2")
    void onlyTheProviderCanAcceptOrDeclineAndOnlyTheCustomerCanWithdraw() {
        String reservationId = aRequestedReservation();
        String path = "/reservations/" + reservationId;

        assertThat(app.homa.post(path + "/accept", app.aisyah(), null).status()).isEqualTo(404);
        assertThat(app.homa.post(path + "/decline", app.aisyah(), null).status()).isEqualTo(404);
        assertThat(app.homa.post(path + "/withdraw", app.azman(), null).status()).isEqualTo(404);
        assertThat(app.homa.post(path + "/accept", app.zainab(), null).status()).isEqualTo(404);
        assertThat(app.homa.get(path, app.aisyah()).json().get("status").asString()).isEqualTo("Requested");
    }

    @Test
    @Tag("CHANGE-2")
    void aReservationThatIsAlreadyReservedCannotBeWithdrawnOrAcceptedAgain() {
        String reservationId = aRequestedReservation();
        String path = "/reservations/" + reservationId;
        app.homa.post(path + "/accept", app.azman(), null);

        Response withdrawn = app.homa.post(path + "/withdraw", app.aisyah(), null);
        Response acceptedAgain = app.homa.post(path + "/accept", app.azman(), null);

        assertThat(withdrawn.status()).isEqualTo(422);
        assertThat(acceptedAgain.status()).isEqualTo(422);
        assertThat(app.homa.get(path, app.aisyah()).json().get("status").asString()).isEqualTo("Reserved");
    }

    @Test
    @Tag("HANDLE-3")
    void onlyTheProviderOfAReservationCanCompleteIt() {
        String reservationId = aRequestedReservation();
        app.homa.post("/reservations/" + reservationId + "/accept", app.azman(), null);
        String path = "/reservations/" + reservationId + "/complete";

        assertThat(app.homa.post(path, app.aisyah(), PHOTOS).status()).isEqualTo(404);
        assertThat(app.homa.post(path, app.zainab(), PHOTOS).status()).isEqualTo(404);
        assertThat(app.homa.post("/reservations/no-such-reservation/complete", app.azman(), PHOTOS).status())
                .isEqualTo(404);
        assertThat(app.homa.get("/reservations/" + reservationId, app.aisyah()).json().get("status").asString())
                .isEqualTo("Reserved");
    }

    @Test
    @Tag("HANDLE-3")
    void aJobThatHasNotEndedYetCannotBeCompleted() {
        String reservationId = aRequestedReservation();
        app.homa.post("/reservations/" + reservationId + "/accept", app.azman(), null);

        Response refused = app.homa.post("/reservations/" + reservationId + "/complete", app.azman(), PHOTOS);

        assertThat(refused.status()).isEqualTo(422);
        assertThat(message(refused)).isEqualTo("The job has not ended yet");
    }

    @Test
    @Tag("HANDLE-3")
    void aReservationThatIsStillRequestedCannotBeCompleted() {
        String reservationId = aRequestedReservation();

        Response refused = app.homa.post("/reservations/" + reservationId + "/complete", app.azman(), PHOTOS);

        assertThat(refused.status()).isEqualTo(422);
        assertThat(message(refused)).isEqualTo("Only a Reserved reservation can be completed. This one is Requested");
    }

    @Test
    @Tag("JOB-3")
    void aJobIsNotCompletedWithoutAnAfterPhoto() {
        String reservationId = aRequestedReservation();
        app.homa.post("/reservations/" + reservationId + "/accept", app.azman(), null);
        String path = "/reservations/" + reservationId + "/complete";
        app.clock.moveTo(HomaApp.jobEnd(saturday, "12:00"));

        assertThat(message(app.homa.post(path, app.azman(), "{\"afterPhotos\": []}")))
                .isEqualTo("Add at least one after-photo to complete the job");
        assertThat(message(app.homa.post(path, app.azman(), "{}")))
                .isEqualTo("Add at least one after-photo to complete the job");
        assertThat(app.homa.post(path, app.azman(), "not json").status()).isEqualTo(400);
        assertThat(app.homa.get("/reservations/" + reservationId, app.aisyah()).json().get("status").asString())
                .isEqualTo("Reserved");
    }

    private String aJobThatHasEnded() {
        String reservationId = aReservedReservation();
        app.clock.moveTo(HomaApp.jobEnd(saturday, "12:00"));
        return reservationId;
    }

    @Test
    @Tag("HANDLE-3")
    void theProviderUploadsTheAfterPhotoStraightToStorageAndTheCustomerCanSeeIt() {
        String reservationId = aJobThatHasEnded();

        Response completed = app.azmanCompletesTheJob(reservationId);

        assertThat(completed.status()).as(completed.body()).isEqualTo(200);
        String viewUrl = app.homa
                .get("/reservations/" + reservationId, app.aisyah())
                .json()
                .get("afterPhotos")
                .get(0)
                .asString();
        RunningHoma.Download photo = app.homa.download(viewUrl);
        assertThat(photo.status()).isEqualTo(200);
        assertThat(photo.file()).hasSize(2048);
    }

    @Test
    @Tag("HANDLE-3")
    void onlyTheProviderOfTheReservationIsGivenAPlaceToUpload() {
        String reservationId = aReservedReservation();
        String path = "/reservations/" + reservationId + "/after-photos";
        String body = "{\"contentType\": \"image/jpeg\", \"sizeBytes\": 2048}";

        assertThat(app.homa.post(path, app.azman(), body).status()).isEqualTo(201);
        assertThat(app.homa.post(path, app.aisyah(), body).status()).isEqualTo(404);
        assertThat(app.homa.post(path, app.zainab(), body).status()).isEqualTo(404);
        assertThat(app.homa.post(path, ANYONE, body).status()).isEqualTo(401);
    }

    @Test
    @Tag("HANDLE-3")
    void aFileThatIsNotAPhotoOrIsTooLargeIsRefusedBeforeAnythingIsUploaded() {
        String reservationId = aReservedReservation();
        String path = "/reservations/" + reservationId + "/after-photos";

        Response pdf = app.homa.post(path, app.azman(), "{\"contentType\": \"application/pdf\", \"sizeBytes\": 2048}");
        Response huge = app.homa.post(path, app.azman(), "{\"contentType\": \"image/png\", \"sizeBytes\": 52428800}");

        assertThat(pdf.status()).isEqualTo(400);
        assertThat(message(pdf)).isEqualTo("A photo is a JPEG, PNG, WebP or HEIC image");
        assertThat(huge.status()).isEqualTo(400);
        assertThat(message(huge)).isEqualTo("A photo is at most 10 MB");
    }

    @Test
    @Tag("HANDLE-3")
    void aJobCannotBeCompletedWithAPhotoThatWasNeverUploaded() {
        String reservationId = aJobThatHasEnded();
        Response slot = app.homa.post(
                "/reservations/" + reservationId + "/after-photos",
                app.azman(),
                "{\"contentType\": \"image/jpeg\", \"sizeBytes\": 2048}");

        Response refused = app.homa.post(
                "/reservations/" + reservationId + "/complete",
                app.azman(),
                "{\"afterPhotos\": [\"" + slot.json().get("key").asString() + "\"]}");
        Response made = app.homa.post(
                "/reservations/" + reservationId + "/complete", app.azman(), "{\"afterPhotos\": [\"photos/made-up.jpg\"]}");

        assertThat(refused.status()).isEqualTo(422);
        assertThat(message(refused)).isEqualTo("Upload the after-photo for this reservation before marking the job Completed");
        assertThat(made.status()).isEqualTo(422);
        assertThat(app.homa.get("/reservations/" + reservationId, app.aisyah()).json().get("status").asString())
                .isEqualTo("Reserved");
    }

    private String aReservedReservation() {
        String reservationId = aRequestedReservation();
        app.homa.post("/reservations/" + reservationId + "/accept", app.azman(), null);
        return reservationId;
    }

    @Test
    @Tag("CHANGE-4")
    void theCustomerSeesWhatCancellingCostsAndCancelsForFreeMoreThanADayBeforeTheJob() {
        String reservationId = aReservedReservation();
        String path = "/reservations/" + reservationId;

        Response quote = app.homa.get(path + "/cancellation", app.aisyah());
        Response cancelled = app.homa.post(path + "/cancel", app.aisyah(), null);

        assertThat(quote.status()).isEqualTo(200);
        assertThat(quote.json().get("customerPaysSen").asLong()).isZero();
        assertThat(quote.json().get("customerRefundSen").asLong()).isEqualTo(7000);
        assertThat(cancelled.status()).isEqualTo(200);
        assertThat(cancelled.json().get("status").asString()).isEqualTo("Cancelled");
        assertThat(cancelled.json().get("customerRefundSen").asLong()).isEqualTo(7000);
        assertThat(app.homa.get(path, app.azman()).json().get("status").asString()).isEqualTo("Cancelled");
    }

    @Test
    @Tag("HANDLE-2")
    void theProviderCancelsAReservedReservationAndTheCustomerIsRefundedInFull() {
        String reservationId = aReservedReservation();

        Response cancelled = app.homa.post("/reservations/" + reservationId + "/provider-cancel", app.azman(), null);

        assertThat(cancelled.status()).isEqualTo(200);
        assertThat(cancelled.json().get("status").asString()).isEqualTo("Cancelled");
        assertThat(cancelled.json().get("customerRefundSen").asLong()).isEqualTo(7000);
    }

    @Test
    @Tag("CHANGE-4")
    @Tag("HANDLE-2")
    void onlyTheCustomerCancelsAndQuotesAndOnlyTheProviderCancelsAsProvider() {
        String reservationId = aReservedReservation();
        String path = "/reservations/" + reservationId;

        assertThat(app.homa.post(path + "/cancel", app.azman(), null).status()).isEqualTo(404);
        assertThat(app.homa.get(path + "/cancellation", app.azman()).status()).isEqualTo(404);
        assertThat(app.homa.post(path + "/provider-cancel", app.aisyah(), null).status()).isEqualTo(404);
        assertThat(app.homa.post(path + "/cancel", app.zainab(), null).status()).isEqualTo(404);
        assertThat(app.homa.post("/reservations/no-such-reservation/cancel", app.aisyah(), null).status())
                .isEqualTo(404);
        assertThat(app.homa.get(path, app.aisyah()).json().get("status").asString()).isEqualTo("Reserved");
    }

    @Test
    @Tag("CHANGE-2")
    void aRequestStillWaitingForAnAnswerCannotBeCancelledOrQuoted() {
        String reservationId = aRequestedReservation();
        String path = "/reservations/" + reservationId;
        String expected = "Only a Reserved reservation can be cancelled. This one is Requested";

        Response cancelled = app.homa.post(path + "/cancel", app.aisyah(), null);
        Response quote = app.homa.get(path + "/cancellation", app.aisyah());
        Response byProvider = app.homa.post(path + "/provider-cancel", app.azman(), null);

        assertThat(cancelled.status()).isEqualTo(422);
        assertThat(message(cancelled)).isEqualTo(expected);
        assertThat(quote.status()).isEqualTo(422);
        assertThat(byProvider.status()).isEqualTo(422);
        assertThat(message(byProvider)).isEqualTo(expected);
    }
}
