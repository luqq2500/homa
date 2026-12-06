package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.customer.usecase.dto.RegisterCustomerRequest;
import com.homa.testsupport.RunningHoma.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What the Customer API answers to a person registering, signed in or not. */
class CustomerApiTest {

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

    private static String message(Response response) {
        return response.json().get("message").asString();
    }

    private JdbcClient jdbc() {
        return app.homa.bean(JdbcClient.class);
    }

    @Test
    @Tag("RES-1")
    void theCustomerRegistersAndGetsHerCustomerId() {
        Response response = app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());

        assertThat(response.status()).isEqualTo(201);
        String customerId = response.json().get("customerId").asString();
        assertThat(jdbc().sql("SELECT name || ' ' || city || ' ' || arrival_note FROM customer WHERE id = :id")
                        .param("id", customerId)
                        .query(String.class)
                        .single())
                .isEqualTo("Aisyah Salak Tinggi Guardhouse: say unit B-12-3");
    }

    @Test
    @Tag("RES-1")
    void aProfilePhotoGoesStraightToStorageAndIsKeptWithTheCustomer() {
        String key = app.uploadsAPhoto("/customer/photo", app.aisyah());

        Response registered = app.homa.post(
                "/customer",
                app.aisyah(),
                HomaApp.aisyahRegisters().replace("\"name\": \"Aisyah\",", "\"name\": \"Aisyah\", \"photoKey\": \"" + key + "\","));

        assertThat(registered.status()).as(registered.body()).isEqualTo(201);
        assertThat(jdbc().sql("SELECT photo_key FROM customer").query(String.class).single()).isEqualTo(key);
    }

    @Test
    @Tag("RES-1")
    void aPhotoThatIsNotAPhotoOrWasNeverSentOrBelongsToSomeoneElseIsRefused() {
        Response notAPhoto = app.homa.post(
                "/customer/photo", app.aisyah(), "{\"contentType\": \"application/pdf\", \"sizeBytes\": 2048}");
        String someoneElses = app.uploadsAPhoto("/customer/photo", app.farid());
        Response slot = app.homa.post(
                "/customer/photo", app.aisyah(), "{\"contentType\": \"image/jpeg\", \"sizeBytes\": 2048}");
        String withPhoto = HomaApp.aisyahRegisters().replace("\"name\": \"Aisyah\",", "\"name\": \"Aisyah\", \"photoKey\": \"%s\",");

        Response unsent = app.homa.post(
                "/customer", app.aisyah(), withPhoto.formatted(slot.json().get("key").asString()));
        Response taken = app.homa.post("/customer", app.aisyah(), withPhoto.formatted(someoneElses));

        assertThat(notAPhoto.status()).isEqualTo(400);
        assertThat(app.homa.post("/customer/photo", null, "{}").status()).isEqualTo(401);
        assertThat(unsent.status()).isEqualTo(422);
        assertThat(message(unsent)).isEqualTo("Upload the profile photo before you register with it");
        assertThat(taken.status()).isEqualTo(422);
        assertThat(jdbc().sql("SELECT count(*) FROM customer").query(Integer.class).single()).isZero();
    }

    @Test
    @Tag("RES-1")
    @Tag("RES-2")
    void googleAndAppleTokensMapToTheCustomer() {
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());

        assertThat(jdbc().sql("SELECT account FROM customer").query(String.class).single())
                .isEqualTo("GOOGLE:" + HomaApp.AISYAH);
        assertThat(app.homa.post("/customer", "not-a-valid-token", HomaApp.aisyahRegisters()).status()).isEqualTo(401);
    }

    @Test
    @Tag("RES-1")
    void registrationAsksForNoPhoneOrId() {
        assertThat(RegisterCustomerRequest.class.getRecordComponents())
                .extracting(java.lang.reflect.RecordComponent::getName)
                .noneMatch(name -> name.toLowerCase().contains("phone") || name.toLowerCase().contains("identity"));
        assertThat(jdbc().sql("""
                        SELECT column_name FROM information_schema.columns
                        WHERE table_name = 'customer'
                          AND (column_name LIKE '%phone%' OR column_name LIKE '%identity%' OR column_name LIKE '%mykad%')""")
                        .query(String.class)
                        .list())
                .isEmpty();
    }

    @Test
    @Tag("RES-1")
    void otherContextsHearThatTheCustomerRegistered() {
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());

        assertThat(jdbc().sql("SELECT count(*) FROM outbox WHERE type LIKE '%CustomerProfileChangedIE'"
                                + " AND delivered_at IS NOT NULL")
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
    }

    @Test
    @Tag("RES-1")
    void aPersonWhoIsNotSignedInCannotRegister() {
        Response response = app.homa.post("/customer", null, HomaApp.aisyahRegisters());

        assertThat(response.status()).isEqualTo(401);
        assertThat(message(response)).isEqualTo("Sign in with Google or Apple to continue");
    }

    @Test
    @Tag("RES-1")
    void aRegistrationThatSkipsTheCurrentTermsIsRefused() {
        Response response = app.homa.post(
                "/customer",
                app.aisyah(),
                """
                {"name": "Aisyah", "address": "12 Jalan Salak 3", "city": "Salak Tinggi",
                 "arrivalNote": "Guardhouse", "agreedTermsVersion": "2020-01"}""");

        assertThat(response.status()).isEqualTo(422);
        assertThat(message(response)).isEqualTo("Agree to the Terms of Service, version 2026-12");
        assertThat(jdbc().sql("SELECT count(*) FROM customer").query(Integer.class).single()).isZero();
    }

    @Test
    @Tag("RES-1")
    void aRegistrationMissingTheArrivalNoteIsRefusedWithWhatIsMissing() {
        Response response = app.homa.post(
                "/customer",
                app.aisyah(),
                """
                {"name": "Aisyah", "address": "12 Jalan Salak 3", "city": "Salak Tinggi",
                 "agreedTermsVersion": "2026-12"}""");

        assertThat(response.status()).isEqualTo(400);
        assertThat(message(response)).isEqualTo("The arrival note is required");
    }

    @Test
    @Tag("RES-2")
    void aSecondRegistrationFromTheSameAccountIsRefused() {
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());

        Response again = app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());

        assertThat(again.status()).isEqualTo(409);
        assertThat(message(again)).isEqualTo("This Google or Apple account already has a customer account");
        assertThat(jdbc().sql("SELECT count(*) FROM customer").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    @Tag("RES-2")
    void anotherPersonWithTheirOwnAccountRegistersSeparately() {
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());

        Response farid = app.homa.post("/customer", app.farid(), HomaApp.aisyahRegisters());

        assertThat(farid.status()).isEqualTo(201);
        assertThat(jdbc().sql("SELECT count(*) FROM customer").query(Integer.class).single()).isEqualTo(2);
    }
}
