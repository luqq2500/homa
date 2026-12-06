package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.testsupport.RunningHoma;
import com.homa.testsupport.RunningHoma.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** What the Chat API answers to people who are not signed in, ask for the impossible, or break a rule. */
class ChatApiTest {

    private static HomaApp app;

    @BeforeAll
    static void start() {
        app = new HomaApp();
    }

    @AfterAll
    static void stop() {
        app.close();
    }

    private String kemasHome;

    @BeforeEach
    void theProviderIsOpenAndACustomerExists() {
        app.homa.forgetEverything();
        kemasHome = app.openKemasHomeOnSaturdays();
        app.homa.post("/customer", app.aisyah(), HomaApp.aisyahRegisters());
    }

    private String anEnquiry() {
        return app.homa
                .post("/chats/enquiries", app.aisyah(), "{\"providerId\": \"" + kemasHome + "\"}")
                .json()
                .get("chatId")
                .asString();
    }

    @Test
    @Tag("CHAT-1")
    void everyChatEndpointNeedsASignIn() {
        String chat = anEnquiry();

        assertThat(app.homa.post("/chats/enquiries", null, "{\"providerId\": \"" + kemasHome + "\"}").status())
                .isEqualTo(401);
        assertThat(app.homa.get("/chats", null).status()).isEqualTo(401);
        assertThat(app.homa.get("/chats/" + chat, null).status()).isEqualTo(401);
        assertThat(app.homa.post("/chats/" + chat + "/messages", null, "{\"text\": \"Hi\"}").status()).isEqualTo(401);
        assertThat(app.homa.get("/support/reservations/" + chat + "/chat", null).status()).isEqualTo(401);
    }

    @Test
    @Tag("CHAT-1")
    void aProviderWhoIsNotACustomerCannotStartAChatAndIsToldToRegister() {
        Response refused = app.homa.post("/chats/enquiries", app.azman(), "{\"providerId\": \"" + kemasHome + "\"}");

        assertThat(refused.status()).isEqualTo(403);
        assertThat(refused.json().get("message").asString()).isEqualTo("Register as a customer before you start a chat");
    }

    @Test
    @Tag("CHAT-1")
    void aProviderThatDoesNotExistCannotBeAsked() {
        Response refused = app.homa.post("/chats/enquiries", app.aisyah(), "{\"providerId\": \"nobody\"}");

        assertThat(refused.status()).isEqualTo(404);
        assertThat(refused.json().get("message").asString()).isEqualTo("There is no provider nobody to ask");
    }

    @Test
    @Tag("CHAT-1")
    void aMessageWithNothingInItIsRefused() {
        Response refused = app.homa.post("/chats/" + anEnquiry() + "/messages", app.aisyah(), "{\"text\": \"   \"}");

        assertThat(refused.status()).isEqualTo(422);
        assertThat(refused.json().get("message").asString()).isEqualTo("A message needs some words or a photo");
    }

    @Test
    @Tag("CHAT-2")
    void aPhotoGoesStraightToStorageAndBothSidesCanSeeItInTheChat() {
        String chat = anEnquiry();
        String key = app.uploadsAPhoto("/chats/" + chat + "/photos", app.aisyah());

        Response sent = app.homa.post(
                "/chats/" + chat + "/messages", app.aisyah(), "{\"text\": \"The gate\", \"photo\": \"" + key + "\"}");

        assertThat(sent.status()).as(sent.body()).isEqualTo(201);
        String seenByAzman = app.homa
                .get("/chats/" + chat, app.azman())
                .json()
                .get("messages")
                .get(0)
                .get("photo")
                .asString();
        RunningHoma.Download photo = app.homa.download(seenByAzman);
        assertThat(photo.status()).isEqualTo(200);
        assertThat(photo.file()).hasSize(2048);
    }

    @Test
    @Tag("CHAT-2")
    void onlyThePartiesOfAChatAreGivenAPlaceToUploadAndAPhotoNeverSentIsRefused() {
        String chat = anEnquiry();
        String path = "/chats/" + chat + "/photos";
        String body = "{\"contentType\": \"image/jpeg\", \"sizeBytes\": 2048}";

        Response forCustomer = app.homa.post(path, app.aisyah(), body);

        assertThat(forCustomer.status()).isEqualTo(201);
        assertThat(app.homa.post(path, app.azman(), body).status()).isEqualTo(201);
        assertThat(app.homa.post(path, app.farid(), body).status()).isEqualTo(404);
        assertThat(app.homa.post(path, null, body).status()).isEqualTo(401);
        assertThat(app.homa.post(path, app.aisyah(), "{\"contentType\": \"text/html\", \"sizeBytes\": 2048}").status())
                .isEqualTo(400);
        Response unsent = app.homa.post(
                "/chats/" + chat + "/messages",
                app.aisyah(),
                "{\"photo\": \"" + forCustomer.json().get("key").asString() + "\"}");
        assertThat(unsent.status()).isEqualTo(422);
        assertThat(unsent.json().get("message").asString())
                .isEqualTo("Upload the photo for this chat before sending it in a message");
        assertThat(app.homa.get("/chats/" + chat, app.aisyah()).json().get("messages").size()).isZero();
    }

    @Test
    @Tag("CHAT-1")
    void aChatThatIsNotYoursReadsAsNotFoundWhetherYouReadItOrWriteInIt() {
        String chat = anEnquiry();
        String farid = app.farid();

        assertThat(app.homa.get("/chats/" + chat, farid).status()).isEqualTo(404);
        assertThat(app.homa.post("/chats/" + chat + "/messages", farid, "{\"text\": \"Hi\"}").status()).isEqualTo(404);
        assertThat(app.homa.get("/chats/nothing", app.aisyah()).status()).isEqualTo(404);
        assertThat(app.homa.get("/chats", farid).json().get("chats").size()).isZero();
    }

    @Test
    @Tag("CHAT-4")
    void onlySupportReadsAReservationsChatAndAnEnquiryIsNotOne() {
        String enquiry = anEnquiry();
        String support = app.signIn.googleWithEmail("google-support", RunningHoma.SUPPORT_EMAIL);

        Response byACustomer = app.homa.get("/support/reservations/" + enquiry + "/chat", app.aisyah());
        Response forAnEnquiry = app.homa.get("/support/reservations/" + enquiry + "/chat", support);

        assertThat(byACustomer.status()).isEqualTo(403);
        assertThat(byACustomer.json().get("message").asString()).isEqualTo("Only Homa Support can do this");
        assertThat(forAnEnquiry.status()).isEqualTo(404);
        assertThat(app.homa.get("/support/reservations/nothing/chat", support).status()).isEqualTo(404);
    }

    @Test
    @Tag("CHAT-3")
    void theListAndTheEnquiryCarryTheOffPlatformReminder() {
        Response enquiry = app.homa.post("/chats/enquiries", app.aisyah(), "{\"providerId\": \"" + kemasHome + "\"}");
        Response list = app.homa.get("/chats", app.aisyah());

        String reminder = "Payments and arrangements made outside Homa are not protected by Homa.";
        assertThat(enquiry.json().get("reminder").asString()).isEqualTo(reminder);
        assertThat(list.json().get("reminder").asString()).isEqualTo(reminder);
    }
}
