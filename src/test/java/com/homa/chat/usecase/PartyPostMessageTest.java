package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.exception.ChatRuleViolation;
import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.PostMessageResponse;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.chat.usecase.exception.ChatNotFound;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Aisyah and Azman talk in the Enquiry and in the chat of Aisyah's Saturday reservation. */
class PartyPostMessageTest {

    private static final Instant FRIDAY_18_00 = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant SUNDAY_10_00 = Instant.parse("2026-12-13T02:00:00Z");
    private static final Instant SUNDAY_13_59 = Instant.parse("2026-12-13T05:59:00Z");
    private static final Instant MONDAY_9_00 = Instant.parse("2026-12-14T01:00:00Z");

    private final ChatWorld world = new ChatWorld();

    private PostMessageResponse says(String account, String chatId, String text, String photo) {
        return world.post.post(new PostMessageRequest(account, chatId, text, photo));
    }

    private String anEnquiry() {
        return world.startEnquiry.start(new StartEnquiryRequest(ChatWorld.AISYAH, ChatWorld.KEMAS_HOME)).chatId();
    }

    @Test
    @Tag("CHAT-1")
    void providerCanReplyToAnEnquiry() {
        String enquiry = anEnquiry();

        PostMessageResponse question = says(ChatWorld.AISYAH, enquiry, "Do you bring a ladder?", null);
        PostMessageResponse reply = says(ChatWorld.AZMAN, enquiry, "Yes, we bring our own.", null);

        assertThat(question.author()).isEqualTo("CUSTOMER");
        assertThat(question.sentAt()).isEqualTo(world.clock.instant());
        assertThat(reply.author()).isEqualTo("PROVIDER");
        assertThat(world.chats.find(new com.homa.chat.domain.ChatId(enquiry)).orElseThrow().messages()).hasSize(2);
    }

    @Test
    @Tag("CHAT-3")
    void everyChatResponseCarriesTheOffPlatformReminder() {
        PostMessageResponse message = says(ChatWorld.AISYAH, anEnquiry(), "Hello", null);

        assertThat(message.reminder()).isEqualTo(Chat.OFF_PLATFORM_REMINDER);
    }

    @Test
    @Tag("CHAT-2")
    void theProviderSendsAPhotoOfTheHelpersOnFridayWithNoWords() {
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(FRIDAY_18_00);

        String key = world.uploadsAPhoto(ChatWorld.AZMAN, ChatWorld.RESERVATION);

        PostMessageResponse photo = says(ChatWorld.AZMAN, ChatWorld.RESERVATION, null, key);

        assertThat(photo.author()).isEqualTo("PROVIDER");
        assertThat(photo.photo()).isEqualTo("https://files.example/view/" + key);
        assertThat(photo.text()).isEmpty();
    }

    @Test
    @Tag("CHAT-2")
    void aMessageWithoutWordsOrAPhotoIsRefused() {
        world.theCustomersSaturdayJobIsRequested();

        assertThatThrownBy(() -> says(ChatWorld.AISYAH, ChatWorld.RESERVATION, "  ", null))
                .isInstanceOf(ChatRuleViolation.class);
    }

    @Test
    @Tag("CHAT-2")
    void theCustomerWritesAboutAMissedCornerOnSundayMorningWhileTheWindowIsOpen() {
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(SUNDAY_10_00);

        PostMessageResponse message = says(ChatWorld.AISYAH, ChatWorld.RESERVATION, "You missed a corner", null);

        assertThat(message.text()).isEqualTo("You missed a corner");
    }

    @Test
    @Tag("CHAT-2")
    void theCustomerCanStillWriteOneMinuteBeforeTheProtectionWindowEnds() {
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(SUNDAY_13_59);

        assertThat(says(ChatWorld.AISYAH, ChatWorld.RESERVATION, "One last thing", null).text())
                .isEqualTo("One last thing");
    }

    @Test
    @Tag("CHAT-5")
    void theCustomerCannotReplyOnMondayBecauseTheProtectionWindowHasEnded() {
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(MONDAY_9_00);

        assertThatThrownBy(() -> says(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Thank you", null))
                .isInstanceOf(ChatRuleViolation.class)
                .hasMessage("This chat is read-only, so no new messages can be sent");
    }

    @Test
    @Tag("CHAT-5")
    void theCustomerCannotWriteOnceHerReservationWasCancelledBeforeTheJob() {
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(FRIDAY_18_00);
        world.theCustomersSaturdayJobEnds(true);

        assertThatThrownBy(() -> says(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Sorry", null))
                .isInstanceOf(ChatRuleViolation.class);
    }

    @Test
    @Tag("CHAT-5")
    void anEnquiryStillTakesMessagesAfterAReservationChatWentReadOnly() {
        String enquiry = anEnquiry();
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(MONDAY_9_00);

        assertThat(says(ChatWorld.AISYAH, enquiry, "Can I book you again?", null).text())
                .isEqualTo("Can I book you again?");
    }

    @Test
    @Tag("CHAT-1")
    void anotherCustomerCannotWriteInTheCustomersChatAndItReadsAsNotFound() {
        world.theCustomersSaturdayJobIsRequested();

        assertThatThrownBy(() -> says(ChatWorld.MEI, ChatWorld.RESERVATION, "Hello", null))
                .isInstanceOf(ChatNotFound.class)
                .hasMessage("There is no chat reservation-1 for you");
    }

    @Test
    @Tag("CHAT-1")
    void aPersonWhoIsNotRegisteredAtAllCannotWriteInAChat() {
        world.theCustomersSaturdayJobIsRequested();

        assertThatThrownBy(() -> says("GOOGLE:google-stranger", ChatWorld.RESERVATION, "Hello", null))
                .isInstanceOf(ChatNotFound.class);
    }

    @Test
    @Tag("CHAT-1")
    void aChatThatDoesNotExistIsNotFound() {
        assertThatThrownBy(() -> says(ChatWorld.AISYAH, "nothing", "Hello", null)).isInstanceOf(ChatNotFound.class);
    }
}
