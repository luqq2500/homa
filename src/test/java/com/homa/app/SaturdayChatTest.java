package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.testsupport.Eventually;
import com.homa.testsupport.RunningHoma;
import com.homa.testsupport.RunningHoma.Response;
import com.homa.testsupport.TestMedia;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Slice 5's exit check, through the real HTTP API and the clock moved to the days it happens on: Aisyah's Saturday job at
 * Kemas Home has a chat from the moment it is Requested, and on Monday, once the Protection Window has ended on Sunday at
 * 14:00, she can read it but not reply.
 */
class SaturdayChatTest {

    private static final String REMINDER = "Payments and arrangements made outside Homa are not protected by Homa.";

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
    private final Instant jobStart = HomaApp.jobEnd(saturday, "10:00");
    private String kemasHome;
    private String support;

    @BeforeEach
    void theProviderIsOpenAndACustomerExists() {
        app.homa.forgetEverything();
        kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/provider/team/helpers", app.azman(), "{\"verificationId\": \"v-nurul\"}");
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());
        support = app.signIn.googleWithEmail("google-support", RunningHoma.SUPPORT_EMAIL);
    }

    @AfterEach
    void theClockRunsOnTheRealTimeAgain() {
        app.clock.reset();
    }

    /** Aisyah pays for the Saturday job and it is Requested, so its chat opens. The reservation ID names the chat too. */
    private String aRequestedJob() {
        Response started = app.homa.post(
                "/reservations/checkouts",
                app.aisyah(),
                """
                {"providerId": "%s", "jobs": ["kitchen cleaning", "laundry folding"], "date": "%s", "startTime": "10:00",
                 "minutes": 240, "helpers": 2}"""
                        .formatted(kemasHome, saturday));
        assertThat(started.status()).as(started.body()).isEqualTo(201);
        String reservationId = started.json().get("checkoutId").asString();
        app.homa.post("/payments/checkouts/" + reservationId, app.aisyah(), null);
        assertThat(app.paymentIsConfirmed("card-" + reservationId, reservationId).status()).isEqualTo(204);
        return reservationId;
    }

    private String aReservedJob() {
        String reservationId = aRequestedJob();
        assertThat(app.homa.post("/reservations/" + reservationId + "/accept", app.azman(), null).status())
                .isEqualTo(200);
        return reservationId;
    }

    private Response says(String token, String chatId, String body) {
        return app.homa.post("/chats/" + chatId + "/messages", token, body);
    }

    private Response viewedBy(String token, String chatId) {
        return app.homa.get("/chats/" + chatId, token);
    }

    @Test
    @Tag("CHAT-4")
    void onlyThePartiesAndSupportCanReadAChat() {
        String reservationId = aReservedJob();
        Eventually.within(Duration.ofSeconds(10), () ->
                assertThat(viewedBy(app.aisyah(), reservationId).status()).isEqualTo(200));

        assertThat(viewedBy(app.azman(), reservationId).status()).isEqualTo(200);
        assertThat(viewedBy(app.farid(), reservationId).status()).isEqualTo(404);
        assertThat(app.homa.get("/support/reservations/" + reservationId + "/chat", app.farid()).status())
                .isEqualTo(403);
        assertThat(app.homa.get("/support/reservations/" + reservationId + "/chat", app.aisyah()).status())
                .isEqualTo(403);
        Response bySupport = app.homa.get("/support/reservations/" + reservationId + "/chat", support);
        assertThat(bySupport.status()).as(bySupport.body()).isEqualTo(200);
    }

    @Test
    @Tag("CHAT-2")
    @Tag("CHAT-3")
    @Tag("CHAT-4")
    @Tag("CHAT-5")
    void saturdaysChatIsOpenThroughTheWeekendAndReadOnlyOnMonday() {
        String reservationId = aRequestedJob();
        Eventually.within(Duration.ofSeconds(10), () ->
                assertThat(viewedBy(app.aisyah(), reservationId).status()).isEqualTo(200));
        app.clock.moveTo(jobStart.minus(Duration.ofHours(16)));

        String key = app.uploadsAPhoto("/chats/" + reservationId + "/photos", app.azman());
        Response photo = says(app.azman(), reservationId, "{\"photo\": \"" + key + "\"}");
        app.clock.moveTo(HomaApp.jobEnd(saturday.plusDays(1), "10:00"));
        Response corner = says(app.aisyah(), reservationId, "{\"text\": \"You missed a corner by the fridge\"}");

        assertThat(photo.status()).as(photo.body()).isEqualTo(201);
        assertThat(photo.json().get("author").asString()).isEqualTo("PROVIDER");
        assertThat(corner.status()).as(corner.body()).isEqualTo(201);
        assertThat(corner.json().get("reminder").asString()).isEqualTo(REMINDER);

        app.clock.moveTo(HomaApp.jobEnd(saturday.plusDays(2), "09:00"));
        Response reply = says(app.aisyah(), reservationId, "{\"text\": \"Thank you\"}");
        Response onMonday = viewedBy(app.aisyah(), reservationId);
        Response forSupport = app.homa.get("/support/reservations/" + reservationId + "/chat", support);

        assertThat(reply.status()).isEqualTo(422);
        assertThat(reply.json().get("message").asString())
                .isEqualTo("This chat is read-only, so no new messages can be sent");
        assertThat(onMonday.status()).isEqualTo(200);
        assertThat(onMonday.json().get("open").asBoolean()).isFalse();
        assertThat(onMonday.json().get("messages").size()).isEqualTo(2);
        assertThat(onMonday.json().get("messages").get(0).get("photo").asString())
                .contains("/" + TestMedia.BUCKET + "/" + key)
                .contains("X-Amz-Signature");
        assertThat(onMonday.json().get("reminder").asString()).isEqualTo(REMINDER);
        assertThat(forSupport.status()).as(forSupport.body()).isEqualTo(200);
        assertThat(forSupport.json().get("messages").size()).isEqualTo(2);
        assertThat(forSupport.json().get("reminder").asString()).isEqualTo(REMINDER);
    }

    @Test
    @Tag("CHAT-1")
    void theCustomerAsksTheProviderAboutALadderAndWhenSheReservesANewChatOpensAndTheEnquiryStaysOpenOnMonday() {
        Response enquiry = app.homa.post("/chats/enquiries", app.aisyah(), "{\"providerId\": \"" + kemasHome + "\"}");
        String enquiryId = enquiry.json().get("chatId").asString();
        says(app.aisyah(), enquiryId, "{\"text\": \"Do you bring a ladder?\"}");
        Response again = app.homa.post("/chats/enquiries", app.aisyah(), "{\"providerId\": \"" + kemasHome + "\"}");

        Response azmansChats = app.homa.get("/chats", app.azman());
        says(app.azman(), enquiryId, "{\"text\": \"Yes, we bring our own.\"}");
        String reservationId = aRequestedJob();
        app.clock.moveTo(HomaApp.jobEnd(saturday.plusDays(2), "09:00"));
        Response theEnquiryOnMonday = viewedBy(app.aisyah(), enquiryId);
        Response aisyahsChats = app.homa.get("/chats", app.aisyah());

        assertThat(enquiry.status()).as(enquiry.body()).isEqualTo(201);
        assertThat(enquiry.json().get("kind").asString()).isEqualTo("ENQUIRY");
        assertThat(again.json().get("chatId").asString()).isEqualTo(enquiryId);
        assertThat(azmansChats.json().get("chats").size()).isEqualTo(1);
        assertThat(azmansChats.json().get("chats").get(0).get("chatId").asString()).isEqualTo(enquiryId);
        assertThat(theEnquiryOnMonday.json().get("open").asBoolean()).isTrue();
        assertThat(theEnquiryOnMonday.json().get("messages").size()).isEqualTo(2);
        assertThat(says(app.aisyah(), enquiryId, "{\"text\": \"Can I book you again?\"}").status()).isEqualTo(201);
        assertThat(aisyahsChats.json().get("chats").size()).isEqualTo(2);
        assertThat(viewedBy(app.aisyah(), reservationId).json().get("open").asBoolean()).isFalse();
    }

    @Test
    @Tag("CHAT-5")
    void aCancellationBeforeTheJobStartsClosesTheChatAtOnce() {
        String reservationId = aReservedJob();
        says(app.aisyah(), reservationId, "{\"text\": \"Hello Azman\"}");

        assertThat(app.homa.post("/reservations/" + reservationId + "/cancel", app.aisyah(), null).status())
                .isEqualTo(200);

        Eventually.within(Duration.ofSeconds(10), () -> {
            assertThat(viewedBy(app.aisyah(), reservationId).json().get("open").asBoolean()).isFalse();
            assertThat(says(app.azman(), reservationId, "{\"text\": \"Sorry to hear\"}").status()).isEqualTo(422);
        });
        assertThat(viewedBy(app.azman(), reservationId).json().get("messages").size()).isEqualTo(1);
    }

    @Test
    @Tag("CHAT-5")
    void aCancellationAfterTheJobStartedLeavesTheChatOpenUntilTheWindowEnds() {
        String reservationId = aReservedJob();
        app.clock.moveTo(jobStart.plus(Duration.ofMinutes(30)));

        assertThat(app.homa.post("/reservations/" + reservationId + "/cancel", app.aisyah(), null).status())
                .isEqualTo(200);

        assertThat(says(app.aisyah(), reservationId, "{\"text\": \"Why did you stop?\"}").status()).isEqualTo(201);
        assertThat(viewedBy(app.azman(), reservationId).json().get("open").asBoolean()).isTrue();
    }
}
