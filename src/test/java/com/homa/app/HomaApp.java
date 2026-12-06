package com.homa.app;

import com.homa.testsupport.MovableClock;
import com.homa.testsupport.RunningHoma;
import com.homa.testsupport.RunningHoma.Response;
import com.homa.testsupport.StubGateway;
import com.homa.testsupport.TestSignIn;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * The application as the API tests see it: Google's keys, the identity, payment and calendar gateways all stand-ins,
 * and a few people Homa can verify. Siti and Nurul are helpers, Azman and Zainab own providers, and Aisyah and Farid
 * are customers.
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
    final MovableClock clock = new MovableClock();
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
        payments.answers("/payments/start", 200, "{\"paymentUrl\": \"https://pay.example/checkout\"}");
        payments.answers("/payments/refund", 200, "{\"refunded\": true}");
        payments.answers("/payments/transfer", 200, "{\"transferred\": true}");
        calendar.answers("/calendars/connect", 200, "{\"calendarReference\": \"cal_azman\"}");
        calendar.answers("/calendars/busy", 200, "{\"busy\": []}");
        homa = RunningHoma.start(keys, identity, payments, calendar, clock);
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
        String providerId = homa.post("/provider", azman(), "{\"verificationId\": \"v-azman\"}")
                .json()
                .get("providerId")
                .asString();
        homa.put("/provider/offering", azman(), kemasHomeOffering());
        return providerId;
    }

    /**
     * Kemas Home as a customer finds it on a Saturday: opened, offering set, bank account verified, Siti added and
     * Saturday working hours from 08:00 to 17:00. Returns its provider ID.
     */
    String openKemasHomeOnSaturdays() {
        String providerId = openKemasHome();
        homa.put("/provider/payout-account", azman(), BANK_ACCOUNT);
        homa.post("/provider/team/helpers", azman(), "{\"verificationId\": \"v-siti\"}");
        homa.put(
                "/provider/working-hours",
                azman(),
                "{\"days\": [{\"dayOfWeek\": \"SATURDAY\", \"from\": \"08:00\", \"to\": \"17:00\"}]}");
        return providerId;
    }

    /** The first Saturday at least three days from now in Malaysia, so a reservation has notice and a long deadline. */
    static LocalDate nextSaturday() {
        LocalDate day = LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur")).plusDays(3);
        while (day.getDayOfWeek() != DayOfWeek.SATURDAY) {
            day = day.plusDays(1);
        }
        return day;
    }

    /** When a job on {@code date} that ends at {@code end} (Malaysian time) is over. */
    static Instant jobEnd(LocalDate date, String end) {
        return date.atTime(LocalTime.parse(end)).atZone(ZoneId.of("Asia/Kuala_Lumpur")).toInstant();
    }

    /** A checkout for kitchen cleaning at Kemas Home on {@code date}, from {@code start}, for {@code minutes} and one helper. */
    static String checkoutAt(String providerId, LocalDate date, String start, int minutes) {
        return """
                {"providerId": "%s", "jobs": ["kitchen cleaning"], "date": "%s", "startTime": "%s",
                 "minutes": %d, "helpers": 1}""".formatted(providerId, date, start, minutes);
    }

    /** Azman asks where to upload an after-photo of the job and sends one there. Gives the key to quote when completing. */
    String azmanUploadsAnAfterPhoto(String reservationId) {
        return uploadsAPhoto("/reservations/" + reservationId + "/after-photos", azman());
    }

    /** Asks the application at {@code slotPath} where to upload a photo, sends one there, and gives the key to quote. */
    String uploadsAPhoto(String slotPath, String token) {
        byte[] photo = new byte[2048];
        Response slot = homa.post(
                slotPath, token, "{\"contentType\": \"image/jpeg\", \"sizeBytes\": " + photo.length + "}");
        if (slot.status() != 201) {
            throw new IllegalStateException("No place to upload: " + slot.status() + " " + slot.body());
        }
        int stored = homa.upload(slot.json().get("uploadUrl").asString(), "image/jpeg", photo);
        if (stored != 200) {
            throw new IllegalStateException("The photo was not stored: " + stored);
        }
        return slot.json().get("key").asString();
    }

    /** Azman uploads an after-photo and marks the job Completed with it. */
    Response azmanCompletesTheJob(String reservationId) {
        String key = azmanUploadsAnAfterPhoto(reservationId);
        return homa.post("/reservations/" + reservationId + "/complete", azman(), "{\"afterPhotos\": [\"" + key + "\"]}");
    }

    /** The payment gateway tells Homa that {@code paymentReference} paid {@code checkoutId}, signed the way it signs. */
    Response paymentIsConfirmed(String paymentReference, String checkoutId) {
        String body = """
                {"paymentReference": "%s", "checkoutId": "%s", "confirmedAt": "%s"}"""
                .formatted(paymentReference, checkoutId, clock.instant());
        return homa.post("/payments/confirmations", "X-Homa-Signature", "sha256=" + sign(body), body);
    }

    /** What the gateway signs {@code body} with: HMAC-SHA256 of it under the secret it shares with Homa, in hex. */
    static String sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(RunningHoma.PAYMENT_WEBHOOK_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** How many times the payment gateway was asked to send {@code paymentReference} back. */
    long refundsOf(String paymentReference) {
        return payments.received().stream()
                .filter(request -> request.path().equals("/payments/refund"))
                .filter(request -> request.body().contains("\"" + paymentReference + "\""))
                .count();
    }

    @Override
    public void close() {
        homa.close();
        for (StubGateway gateway : new StubGateway[] {keys, identity, payments, calendar}) {
            gateway.close();
        }
    }
}
