package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.testsupport.RunningHoma.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Slice 1's exit check, through the real HTTP API: Kemas Home is live and found by a Salak Tinggi homeowner. */
class ProviderReadyTest {

    private static ProviderApp app;

    @BeforeAll
    static void start() {
        app = new ProviderApp();
    }

    @AfterAll
    static void stop() {
        app.close();
    }

    @BeforeEach
    void startWithNothing() {
        app.homa.forgetEverything();
    }

    private static final String ANYONE = null;

    @Test
    @Tag("SETUP-1")
    @Tag("SETUP-2")
    @Tag("TEAM-1")
    @Tag("OFFER-1")
    @Tag("FIND-1")
    @Tag("FIND-2")
    void kemasHomeIsLiveAndFoundByAHomeownerInSalakTinggi() {
        String azman = app.azman();

        // Azman signs in with Google, verifies with his MyKad and opens Kemas Home.
        Response opened = app.homa.post(
                "/provider", azman, "{\"providerName\": \"Kemas Home\", \"verificationId\": \"v-azman\"}");
        assertThat(opened.status()).isEqualTo(201);
        String providerId = opened.json().get("providerId").asString();

        // He sets what Kemas Home offers. It cannot be reserved yet: no payout account, no helper.
        assertThat(app.homa.put("/provider/offering", azman, ProviderApp.kemasHomeOffering()).status()).isEqualTo(204);
        assertThat(salakTinggiProviders().json().get("providers")).isEmpty();

        // His bank account is verified in his name, and it still has no helper.
        Response payout = app.homa.put("/provider/payout-account", azman, ProviderApp.BANK_ACCOUNT);
        assertThat(payout.status()).isEqualTo(200);
        assertThat(payout.json().get("reservable").asBoolean()).isFalse();
        assertThat(salakTinggiProviders().json().get("providers")).isEmpty();

        // He adds Siti, who verified on his phone. Kemas Home goes live.
        Response siti = app.homa.post("/provider/team/helpers", azman, "{\"verificationId\": \"v-siti\"}");
        assertThat(siti.status()).isEqualTo(201);
        assertThat(siti.json().get("name").asString()).isEqualTo("Siti");

        // Aisyah in Salak Tinggi finds it; her sister in Shah Alam does not.
        Response found = salakTinggiProviders();
        assertThat(found.status()).isEqualTo(200);
        assertThat(found.json().get("providers")).hasSize(1);
        assertThat(found.json().get("providers").get(0).get("providerId").asString()).isEqualTo(providerId);
        assertThat(found.json().get("providers").get(0).get("name").asString()).isEqualTo("Kemas Home");
        assertThat(app.homa.get("/providers?city=Shah%20Alam", ANYONE).json().get("providers")).isEmpty();

        // The page shows what FIND-2 asks for.
        Response page = app.homa.get("/providers/" + providerId, ANYONE);
        assertThat(page.status()).isEqualTo(200);
        assertThat(page.json().get("name").asString()).isEqualTo("Kemas Home");
        assertThat(page.json().get("jobs")).extracting(job -> job.asString()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
        assertThat(page.json().get("tools")).extracting(tool -> tool.asString()).containsExactly("vacuum cleaner");
        assertThat(page.json().get("hourlyRateSen").asLong()).isEqualTo(2500);
        assertThat(page.json().get("travelFeeSen").asLong()).isEqualTo(2000);
        assertThat(page.json().get("acceptancePolicy").asString()).isEqualTo("REQUEST");

        // No homeowner or provider response carries anyone's MyKad number (SETUP-6).
        for (Response response : new Response[] {opened, payout, siti, found, page}) {
            assertThat(response.body()).doesNotContain("800101", "950310", "141234", "105678");
        }
    }

    @Test
    @Tag("SETUP-2")
    void whatReservationNeedsToKnowIsAnnouncedThroughTheOutboxOnceKemasHomeIsLive() {
        app.openKemasHome();
        app.homa.put("/provider/payout-account", app.azman(), ProviderApp.BANK_ACCOUNT);
        app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-siti\"}");

        JdbcClient jdbc = app.homa.bean(JdbcClient.class);
        assertThat(jdbc.sql("SELECT count(*) FROM outbox WHERE type LIKE '%ProviderTermsChangedIE' AND delivered_at IS NOT NULL")
                        .query(Integer.class)
                        .single())
                .isGreaterThanOrEqualTo(2);
        assertThat(jdbc.sql("SELECT payload FROM outbox WHERE type LIKE '%PayoutAccountChangedIE'")
                        .query(String.class)
                        .single())
                .contains("acct_maybank")
                .contains("\"verified\":true");
        assertThat(jdbc.sql("SELECT payload FROM outbox WHERE type LIKE '%ProviderTermsChangedIE' ORDER BY created_at DESC LIMIT 1")
                        .query(String.class)
                        .single())
                .contains("\"reservable\":true")
                .contains("Salak Tinggi");
    }

    private Response salakTinggiProviders() {
        return app.homa.get("/providers?city=Salak%20Tinggi", ANYONE);
    }
}
