package com.homa.app;

import com.homa.testsupport.RunningHoma;
import com.homa.testsupport.StubGateway;
import com.homa.testsupport.TestSignIn;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The application as the API tests see it: Google's keys, the identity, payment and calendar gateways all stand-ins,
 * and a few people Homa can verify. Siti and Nurul are helpers, Azman and Zainab own providers, and Aisyah and Farid
 * are homeowners.
 */
final class HomaApp implements AutoCloseable {

    static final String AZMAN = "google-azman";
    static final String ZAINAB = "google-zainab";
    static final String AISYAH = "google-aisyah";
    static final String FARID = "google-farid";

    final TestSignIn signIn = new TestSignIn();
    final AtomicBoolean faceMatches = new AtomicBoolean(true);
    private final StubGateway keys = new StubGateway().answers("/keys", 200, signIn.keysJson());
    private final StubGateway identity = new StubGateway();
    final StubGateway payments = new StubGateway();
    final StubGateway calendar = new StubGateway();
    final RunningHoma homa;

    HomaApp() {
        Map<String, String> results = Map.of(
                "v-azman", result("Azman", "800101141234", "1980-01-01", "CITIZEN", "photos/azman-1"),
                "v-siti", result("Siti", "950310105678", "1995-03-10", "CITIZEN", "photos/siti-1"),
                "v-nurul", result("Nurul", "990909101111", "1999-09-09", "PERMANENT_RESIDENT", "photos/nurul-1"),
                "v-zainab", result("Zainab", "850505055555", "1985-05-05", "CITIZEN", "photos/zainab-1"),
                "v-foreigner", result("Chen", "123456789012", "1985-05-05", "FOREIGNER", "photos/chen-1"));
        identity.repliesWith("/verifications/result", request -> {
            if (request.contains("v-gateway-down")) {
                return new StubGateway.Reply(500, "{\"detail\": \"database password is hunter2\"}");
            }
            return new StubGateway.Reply(200, results.entrySet().stream()
                    .filter(entry -> request.contains("\"" + entry.getKey() + "\""))
                    .map(Map.Entry::getValue)
                    .findFirst()
                    .orElse("{\"passed\": false}"));
        });
        identity.answersWith("/verifications/face-match", request -> "{\"matches\": " + faceMatches.get() + "}");
        payments.answersWith("/payout-accounts/check", request -> request.contains("tok_azman")
                ? "{\"accountReference\": \"acct_maybank\", \"holderMatches\": true}"
                : "{\"accountReference\": \"acct_other\", \"holderMatches\": false}");
        calendar.answers("/calendars/connect", 200, "{\"calendarReference\": \"cal_azman\"}");
        calendar.answers("/calendars/busy", 200, "{\"busy\": []}");
        homa = RunningHoma.start(keys, identity, payments, calendar);
    }

    private static String result(String name, String number, String born, String residency, String photo) {
        return """
                {"passed": true, "name": "%s", "identityNumber": "%s", "dateOfBirth": "%s", "residency": "%s",
                 "facePhotoKey": "%s", "agreedToPrivacyNotice": true, "checkedAt": "2026-12-05T02:00:00Z"}"""
                .formatted(name, number, born, residency, photo);
    }

    String azman() {
        return signIn.google(AZMAN);
    }

    String zainab() {
        return signIn.google(ZAINAB);
    }

    String aisyah() {
        return signIn.google(AISYAH);
    }

    String farid() {
        return signIn.google(FARID);
    }

    /** Aisyah's registration: her home in Salak Tinggi, an arrival note, and the current Terms of Service. */
    static String aisyahRegisters() {
        return """
                {"name": "Aisyah", "address": "12 Jalan Salak 3", "city": "Salak Tinggi",
                 "arrivalNote": "Guardhouse: say unit B-12-3", "agreedTermsVersion": "%s"}""".formatted(RunningHoma.TERMS_VERSION);
    }

    /** Kemas Home's offering as Azman sets it: three jobs and a vacuum cleaner, three cities, RM25 and RM20 travel. */
    static String kemasHomeOffering() {
        return """
                {"jobs": ["kitchen cleaning", "laundry folding"], "tools": ["vacuum cleaner"],
                 "cities": ["Salak Tinggi", "Cyberjaya", "Putrajaya"],
                 "hourlyRateSen": 2500, "travelFeeSen": 2000, "acceptancePolicy": "REQUEST"}""";
    }

    static final String BANK_ACCOUNT = "{\"accountToken\": \"tok_azman\"}";

    String openKemasHome() {
        String providerId = homa.post("/provider", azman(), "{\"providerName\": \"Kemas Home\", \"verificationId\": \"v-azman\"}")
                .json()
                .get("providerId")
                .asString();
        homa.put("/provider/offering", azman(), kemasHomeOffering());
        return providerId;
    }

    @Override
    public void close() {
        homa.close();
        for (StubGateway gateway : new StubGateway[] {keys, identity, payments, calendar}) {
            gateway.close();
        }
    }
}
