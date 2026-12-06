package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.provider.infra.transport.messaging.CalendarSyncSchedule;
import com.homa.testsupport.RunningHoma;
import com.homa.testsupport.RunningHoma.Response;
import com.homa.testsupport.TestSignIn;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What the Provider API answers to people who are not signed in, ask for the impossible, or break a rule. */
class ProviderApiTest {

    private static HomaApp app;

    @BeforeAll
    static void start() {
        app = new HomaApp();
    }

    @AfterAll
    static void stop() {
        app.close();
    }

    @BeforeEach
    void startWithNothing() {
        app.homa.forgetEverything();
    }

    private static final String KEMAS_HOME = "{\"verificationId\": \"v-azman\"}";

    private JdbcClient jdbc() {
        return app.homa.bean(JdbcClient.class);
    }

    private static String message(Response response) {
        return response.json().get("message").asString();
    }

    // Signing in

    @Test
    @Tag("SETUP-9")
    void anProviderMustBeSignedInToActOnTheirProvider() {
        Response response = app.homa.post("/provider", null, KEMAS_HOME);

        assertThat(response.status()).isEqualTo(401);
        assertThat(message(response)).isEqualTo("Sign in with Google or Apple to continue");
    }

    @Test
    @Tag("SETUP-9")
    void aSignInThatIsNotFromGoogleOrAppleIsNotAccepted() {
        Response response = app.homa.post("/provider", "not-a-token", KEMAS_HOME);

        assertThat(response.status()).isEqualTo(401);
    }

    @Test
    @Tag("SETUP-9")
    void signingInWithAppleIsRefusedUntilItIsSetUp() {
        Response response = app.homa.post("/provider", app.signIn.apple("apple-azman"), KEMAS_HOME);

        assertThat(response.status()).isEqualTo(401);
    }

    @Test
    @Tag("SETUP-9")
    @Tag("SETUP-3")
    void onlyTheProvidersOwnSignInCanActForIt() {
        app.openKemasHome();

        Response otherAccount = app.homa.put("/provider/offering", app.zainab(), HomaApp.kemasHomeOffering());

        assertThat(otherAccount.status()).isEqualTo(404);
        assertThat(message(otherAccount)).isEqualTo("This account has no provider");
    }

    @Test
    @Tag("FIND-1")
    void customersLookAtProvidersWithoutSigningIn() {
        assertThat(app.homa.get("/providers?city=Salak%20Tinggi", null).status()).isEqualTo(200);
    }

    @Test
    @Tag("SETUP-9")
    void sameSignInCanHoldACustomerAndAProvider() {
        String providerId = app.openKemasHome();

        Response registered = app.homa.post("/customer", app.azman(), HomaApp.aisyahRegisters());
        Response offering = app.homa.put("/provider/offering", app.azman(), HomaApp.kemasHomeOffering());

        assertThat(registered.status()).isEqualTo(201);
        assertThat(offering.status()).isEqualTo(204);
        assertThat(jdbc().sql("SELECT count(*) FROM provider WHERE id = :id")
                        .param("id", providerId)
                        .query(Integer.class)
                        .single())
                .isOne();
    }

    // Opening a provider

    @Test
    @Tag("SETUP-1")
    void aPersonWhoIsNotACitizenOrPermanentResidentCannotOpenAProvider() {
        Response response = app.homa.post(
                "/provider", app.signIn.google("google-chen"), "{\"verificationId\": \"v-foreigner\"}");

        assertThat(response.status()).isEqualTo(422);
        assertThat(message(response)).contains("Malaysian citizen or permanent resident");
    }

    @Test
    @Tag("SETUP-1")
    void anAccountThatAlreadyHasAProviderCannotOpenAnother() {
        app.homa.post("/provider", app.azman(), KEMAS_HOME);

        Response second = app.homa.post("/provider", app.azman(), "{\"verificationId\": \"v-azman\"}");

        assertThat(second.status()).isEqualTo(409);
    }

    @Test
    void aVerificationThatDidNotPassIsNotAccepted() {
        Response response = app.homa.post(
                "/provider", app.azman(), "{\"verificationId\": \"v-unknown\"}");

        assertThat(response.status()).isEqualTo(422);
        assertThat(message(response)).isEqualTo("The identity check did not pass");
    }

    @Test
    void whenTheIdentityServiceFailsTheProviderIsToldToTryAgainAndNothingInternalLeaks() {
        Response response = app.homa.post(
                "/provider", app.azman(), "{\"verificationId\": \"v-gateway-down\"}");

        assertThat(response.status()).isEqualTo(502);
        assertThat(message(response)).isEqualTo("A service Homa depends on is not available. Try again in a moment.");
        assertThat(response.body()).doesNotContain("hunter2", "identity verification service");
        assertThat(jdbc().sql("SELECT count(*) FROM provider").query(Integer.class).single()).isZero();
    }

    @Test
    void openingAProviderWithNoDetailsIsRefused() {
        Response response = app.homa.post("/provider", app.azman(), null);

        assertThat(response.status()).isEqualTo(400);
    }

    // The offering

    @Test
    @Tag("OFFER-1")
    void aJobThatIsNotAHomaPresetIsNotAccepted() {
        app.homa.post("/provider", app.azman(), KEMAS_HOME);

        Response response = app.homa.put(
                "/provider/offering",
                app.azman(),
                """
                {"jobs": ["window cleaning"], "tools": [], "cities": ["Salak Tinggi"],
                 "hourlyRateSen": 2500, "travelFeeSen": 0, "acceptancePolicy": "REQUEST"}""");

        assertThat(response.status()).isEqualTo(422);
    }

    @Test
    @Tag("OFFER-6")
    void anAcceptancePolicyThatDoesNotExistIsNotAccepted() {
        app.homa.post("/provider", app.azman(), KEMAS_HOME);

        Response response = app.homa.put(
                "/provider/offering",
                app.azman(),
                """
                {"jobs": ["kitchen cleaning"], "tools": [], "cities": ["Salak Tinggi"],
                 "hourlyRateSen": 2500, "travelFeeSen": 0, "acceptancePolicy": "MAYBE"}""");

        assertThat(response.status()).isEqualTo(400);
    }

    @Test
    @Tag("OFFER-3")
    void workingHoursAreSetForTheDaysTheProviderWorks() {
        app.openKemasHome();

        Response response = app.homa.put(
                "/provider/working-hours",
                app.azman(),
                """
                {"days": [{"dayOfWeek": "SATURDAY", "from": "08:00", "to": "17:00"},
                          {"dayOfWeek": "SUNDAY", "from": "09:00", "to": "13:00"}]}""");

        assertThat(response.status()).isEqualTo(204);
        assertThat(jdbc().sql("SELECT count(*) FROM outbox WHERE payload LIKE '%SATURDAY%'").query(Integer.class).single())
                .isEqualTo(1);
    }

    @Test
    @Tag("OFFER-3")
    void workingHoursCannotBeSetBeforeTheOfferingExists() {
        app.homa.post("/provider", app.azman(), KEMAS_HOME);

        Response response = app.homa.put(
                "/provider/working-hours",
                app.azman(),
                "{\"days\": [{\"dayOfWeek\": \"SATURDAY\", \"from\": \"08:00\", \"to\": \"17:00\"}]}");

        assertThat(response.status()).isEqualTo(409);
    }

    // The team

    @Test
    @Tag("TEAM-2")
    void providersTeamChangesStepByStep() {
        app.openKemasHome();
        app.homa.put("/provider/payout-account", app.azman(), HomaApp.BANK_ACCOUNT);
        String siti = app.homa
                .post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-siti\"}")
                .json()
                .get("personId")
                .asString();
        assertThat(app.homa.get("/providers?city=Salak%20Tinggi", null).json().get("providers")).hasSize(1);

        assertThat(app.homa.post("/provider/team/" + siti + "/deactivate", app.azman(), null).status()).isEqualTo(204);
        assertThat(app.homa.get("/providers?city=Salak%20Tinggi", null).json().get("providers")).isEmpty();

        assertThat(app.homa.post("/provider/team/" + siti + "/reactivate", app.azman(), null).status()).isEqualTo(204);
        assertThat(app.homa.get("/providers?city=Salak%20Tinggi", null).json().get("providers")).hasSize(1);

        assertThat(app.homa.post("/provider/team/" + siti + "/remove", app.azman(), null).status()).isEqualTo(204);
        assertThat(app.homa.get("/providers?city=Salak%20Tinggi", null).json().get("providers")).isEmpty();

        Response backAgain = app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-siti\"}");
        assertThat(backAgain.status()).isEqualTo(201);
        assertThat(backAgain.json().get("personId").asString()).isEqualTo(siti);
        assertThat(app.homa.get("/providers?city=Salak%20Tinggi", null).json().get("providers")).hasSize(1);
    }

    @Test
    @Tag("TEAM-2")
    void aHelperAlreadyOnTheTeamCannotBeAddedAgain() {
        app.openKemasHome();
        app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-siti\"}");

        Response again = app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-siti\"}");

        assertThat(again.status()).isEqualTo(422);
        assertThat(message(again)).isEqualTo("The person is already on the team");
    }

    @Test
    @Tag("TEAM-3")
    void theProviderCanJoinTheirOwnTeamAsAHelper() {
        app.openKemasHome();
        app.homa.put("/provider/payout-account", app.azman(), HomaApp.BANK_ACCOUNT);

        assertThat(app.homa.post("/provider/team/self", app.azman(), null).status()).isEqualTo(204);

        assertThat(app.homa.get("/providers?city=Salak%20Tinggi", null).json().get("providers")).hasSize(1);
    }

    @Test
    @Tag("TEAM-4")
    void aPersonWhoIsNotOnThisProvidersTeamCannotBeDeactivated() {
        app.openKemasHome();

        Response response = app.homa.post("/provider/team/nobody/deactivate", app.azman(), null);

        assertThat(response.status()).isEqualTo(422);
    }

    // Photos

    @Test
    @Tag("SETUP-4")
    void aNewPhotoReplacesTheOldOneOnlyWhenTheFaceMatches() {
        app.openKemasHome();
        String azmanId = jdbc().sql("SELECT id FROM person").query(String.class).single();

        String path = "/provider/team/" + azmanId + "/photo";
        String second = app.uploadsAPhoto(path, app.azman());
        String third = app.uploadsAPhoto(path, app.azman());

        app.faceMatches.set(false);
        Response rejected = app.homa.put(path, app.azman(), "{\"photoKey\": \"" + second + "\"}");
        app.faceMatches.set(true);
        Response accepted = app.homa.put(path, app.azman(), "{\"photoKey\": \"" + third + "\"}");

        assertThat(rejected.json().get("replaced").asBoolean()).isFalse();
        assertThat(accepted.json().get("replaced").asBoolean()).isTrue();
        assertThat(jdbc().sql("SELECT photo_key FROM person").query(String.class).single()).isEqualTo(third);
    }

    @Test
    @Tag("SETUP-4")
    void aPhotoThatWasNeverUploadedOrIsNotAPhotoOrIsForSomeoneNotOnTheTeamIsRefused() {
        app.openKemasHome();
        String azmanId = jdbc().sql("SELECT id FROM person").query(String.class).single();
        String path = "/provider/team/" + azmanId + "/photo";
        Response slot = app.homa.post(path, app.azman(), "{\"contentType\": \"image/jpeg\", \"sizeBytes\": 2048}");

        Response unsent = app.homa.put(path, app.azman(), "{\"photoKey\": \"" + slot.json().get("key").asString() + "\"}");
        Response notAPhoto = app.homa.post(path, app.azman(), "{\"contentType\": \"application/pdf\", \"sizeBytes\": 2048}");
        Response stranger = app.homa.post(
                "/provider/team/nobody/photo", app.azman(), "{\"contentType\": \"image/jpeg\", \"sizeBytes\": 2048}");

        assertThat(slot.status()).isEqualTo(201);
        assertThat(unsent.status()).isEqualTo(422);
        assertThat(unsent.json().get("message").asString())
                .isEqualTo("Upload the new photo for this person before replacing the old one");
        assertThat(notAPhoto.status()).isEqualTo(400);
        assertThat(stranger.status()).isEqualTo(404);
        assertThat(app.homa.post(path, null, "{}").status()).isEqualTo(401);
    }

    // Payout account

    @Test
    @Tag("SETUP-2")
    void aPayoutAccountThatIsNotInTheProvidersNameIsNotAccepted() {
        app.openKemasHome();

        Response response = app.homa.put("/provider/payout-account", app.azman(), "{\"accountToken\": \"tok_someone_else\"}");

        assertThat(response.status()).isEqualTo(422);
        assertThat(message(response)).isEqualTo("The payout account must be in the provider's own name");
    }

    // Calendars

    @Test
    @Tag("OFFER-4")
    void aConnectedCalendarsBusyTimeIsReadOnTheSchedule() {
        app.openKemasHome();
        app.calendar.answers(
                "/calendars/busy",
                200,
                "{\"busy\": [{\"start\": \"2026-12-12T02:00:00Z\", \"end\": \"2026-12-12T04:00:00Z\"}]}");
        assertThat(app.homa.post("/provider/calendars", app.azman(), "{\"authorizationCode\": \"code-1\"}").status())
                .isEqualTo(204);

        app.homa.bean(CalendarSyncSchedule.class).run();

        assertThat(jdbc().sql("SELECT count(*) FROM outbox WHERE type LIKE '%ProviderCalendarSyncedIE'")
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
    }

    @Test
    @Tag("OFFER-5")
    void aCalendarThatCannotBeReadKeepsItsLastBusyTime() {
        app.openKemasHome();
        app.calendar.answers(
                "/calendars/busy",
                200,
                "{\"busy\": [{\"start\": \"2026-12-12T02:00:00Z\", \"end\": \"2026-12-12T04:00:00Z\"}]}");
        app.homa.post("/provider/calendars", app.azman(), "{\"authorizationCode\": \"code-1\"}");
        app.homa.bean(CalendarSyncSchedule.class).run();

        app.calendar.answers("/calendars/busy", 503, "{}");
        app.homa.bean(CalendarSyncSchedule.class).run();

        assertThat(jdbc().sql("SELECT count(*) FROM outbox WHERE type LIKE '%ProviderCalendarSyncedIE'")
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
    }

    // Support

    @Test
    @Tag("SETUP-6")
    void supportReadsAnIdentityNumberAndEveryReadIsRecorded() {
        app.openKemasHome();
        String azmanId = jdbc().sql("SELECT id FROM person").query(String.class).single();
        String support = app.signIn.googleWithEmail("google-support", RunningHoma.SUPPORT_EMAIL);

        Response first = app.homa.post("/support/persons/" + azmanId + "/identity-number-views", support, null);
        Response second = app.homa.post("/support/persons/" + azmanId + "/identity-number-views", support, null);

        assertThat(first.status()).isEqualTo(200);
        assertThat(first.json().get("identityNumber").asString()).isEqualTo("800101141234");
        assertThat(second.status()).isEqualTo(200);
        assertThat(jdbc().sql("SELECT count(*) FROM person_number_view").query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    @Tag("SETUP-6")
    void anProviderCannotReadAnIdentityNumber() {
        app.openKemasHome();
        String azmanId = jdbc().sql("SELECT id FROM person").query(String.class).single();

        Response response = app.homa.post("/support/persons/" + azmanId + "/identity-number-views", app.azman(), null);

        assertThat(response.status()).isEqualTo(403);
        assertThat(response.body()).doesNotContain("800101141234");
        assertThat(jdbc().sql("SELECT count(*) FROM person_number_view").query(Integer.class).single()).isZero();
    }

    @Test
    @Tag("SETUP-6")
    void aSupportEmailTheProviderDoesNotVouchForDoesNotCount() {
        app.openKemasHome();
        String azmanId = jdbc().sql("SELECT id FROM person").query(String.class).single();
        String unvouched = app.signIn.token(
                TestSignIn.GOOGLE_ISSUER,
                TestSignIn.CLIENT,
                "google-fake-support",
                Map.of("email", RunningHoma.SUPPORT_EMAIL, "email_verified", false),
                Instant.now().plusSeconds(3600));

        Response response = app.homa.post("/support/persons/" + azmanId + "/identity-number-views", unvouched, null);

        assertThat(response.status()).isEqualTo(403);
    }

    @Test
    @Tag("SETUP-6")
    void supportAsksForAPersonWhoDoesNotExist() {
        String support = app.signIn.googleWithEmail("google-support", RunningHoma.SUPPORT_EMAIL.toUpperCase());

        Response response = app.homa.post("/support/persons/nobody/identity-number-views", support, null);

        assertThat(response.status()).isEqualTo(404);
    }

    // Closing the account

    @Test
    @Tag("SETUP-8")
    void aPersonWhoIsNotSignedInOrHasNoProviderCannotCloseOne() {
        assertThat(app.homa.post("/provider/close", null, null).status()).isEqualTo(401);
        Response noProvider = app.homa.post("/provider/close", app.azman(), null);

        assertThat(noProvider.status()).isEqualTo(404);
    }

    @Test
    @Tag("SETUP-6")
    void providerPageNeverContainsAnIdentityNumber() {
        String providerId = app.openKemasHomeOnSaturdays();
        Response added = app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-nurul\"}");

        for (Response response : new Response[] {
            app.homa.get("/providers/" + providerId, null),
            app.homa.get("/providers?city=Salak%20Tinggi", null),
            added
        }) {
            assertThat(response.json().toString())
                    .doesNotContain("800101141234")
                    .doesNotContain("950310105678")
                    .doesNotContain("990909101111")
                    .doesNotContainIgnoringCase("identityNumber");
        }
    }

    @Test
    @Tag("SETUP-8")
    void theProviderWithNoOpenReservationsClosesAndCustomersNoLongerFindIt() {
        String providerId = app.openKemasHomeOnSaturdays();
        assertThat(app.homa.get("/providers/" + providerId, null).status()).isEqualTo(200);

        Response closed = app.homa.post("/provider/close", app.azman(), null);

        assertThat(closed.status()).isEqualTo(204);
        assertThat(jdbc().sql("SELECT closed FROM provider WHERE id = :id")
                        .param("id", providerId)
                        .query(Boolean.class)
                        .single())
                .isTrue();
        assertThat(app.homa.get("/providers/" + providerId, null).status()).isEqualTo(404);
        assertThat(app.homa.get("/providers?city=Salak%20Tinggi", null).json().toString()).doesNotContain(providerId);
        Response closedAgain = app.homa.post("/provider/close", app.azman(), null);
        assertThat(closedAgain.status()).isEqualTo(422);
        assertThat(message(closedAgain)).isEqualTo("This provider is already closed");
    }
}
