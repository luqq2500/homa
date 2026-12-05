package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.testsupport.RunningHoma.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What the Homeowner API answers to a person registering, signed in or not. */
class HomeownerApiTest {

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
    void aisyahRegistersAndGetsHerHomeownerId() {
        Response response = app.homa.post("/homeowner", app.aisyah(), HomaApp.aisyahRegisters());

        assertThat(response.status()).isEqualTo(201);
        String homeownerId = response.json().get("homeownerId").asString();
        assertThat(jdbc().sql("SELECT name || ' ' || city || ' ' || arrival_note FROM homeowner WHERE id = :id")
                        .param("id", homeownerId)
                        .query(String.class)
                        .single())
                .isEqualTo("Aisyah Salak Tinggi Guardhouse: say unit B-12-3");
    }

    @Test
    @Tag("RES-1")
    void whoAisyahIsComesFromHerSignInAndNotFromWhatSheSends() {
        app.homa.post("/homeowner", app.aisyah(), HomaApp.aisyahRegisters());

        assertThat(jdbc().sql("SELECT account FROM homeowner").query(String.class).single())
                .isEqualTo("GOOGLE:" + HomaApp.AISYAH);
    }

    @Test
    @Tag("RES-1")
    void otherContextsHearThatAisyahRegistered() {
        app.homa.post("/homeowner", app.aisyah(), HomaApp.aisyahRegisters());

        assertThat(jdbc().sql("SELECT count(*) FROM outbox WHERE type LIKE '%HomeownerProfileChangedIE'"
                                + " AND delivered_at IS NOT NULL")
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
    }

    @Test
    @Tag("RES-1")
    void aPersonWhoIsNotSignedInCannotRegister() {
        Response response = app.homa.post("/homeowner", null, HomaApp.aisyahRegisters());

        assertThat(response.status()).isEqualTo(401);
        assertThat(message(response)).isEqualTo("Sign in with Google or Apple to continue");
    }

    @Test
    @Tag("RES-1")
    void aRegistrationThatSkipsTheCurrentTermsIsRefused() {
        Response response = app.homa.post(
                "/homeowner",
                app.aisyah(),
                """
                {"name": "Aisyah", "address": "12 Jalan Salak 3", "city": "Salak Tinggi",
                 "arrivalNote": "Guardhouse", "agreedTermsVersion": "2020-01"}""");

        assertThat(response.status()).isEqualTo(422);
        assertThat(message(response)).isEqualTo("Agree to the Terms of Service, version 2026-12");
        assertThat(jdbc().sql("SELECT count(*) FROM homeowner").query(Integer.class).single()).isZero();
    }

    @Test
    @Tag("RES-1")
    void aRegistrationMissingTheArrivalNoteIsRefusedWithWhatIsMissing() {
        Response response = app.homa.post(
                "/homeowner",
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
        app.homa.post("/homeowner", app.aisyah(), HomaApp.aisyahRegisters());

        Response again = app.homa.post("/homeowner", app.aisyah(), HomaApp.aisyahRegisters());

        assertThat(again.status()).isEqualTo(409);
        assertThat(message(again)).isEqualTo("This Google or Apple account already has a homeowner account");
        assertThat(jdbc().sql("SELECT count(*) FROM homeowner").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    @Tag("RES-2")
    void anotherPersonWithTheirOwnAccountRegistersSeparately() {
        app.homa.post("/homeowner", app.aisyah(), HomaApp.aisyahRegisters());

        Response farid = app.homa.post("/homeowner", app.farid(), HomaApp.aisyahRegisters());

        assertThat(farid.status()).isEqualTo(201);
        assertThat(jdbc().sql("SELECT count(*) FROM homeowner").query(Integer.class).single()).isEqualTo(2);
    }
}
