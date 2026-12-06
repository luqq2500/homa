package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.chat.usecase.dto.ViewChatRequest;
import com.homa.chat.usecase.dto.ViewChatResponse;
import com.homa.chat.usecase.exception.ChatNotFound;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Aisyah and Azman read the chat of Aisyah's Saturday reservation. */
class PartyViewChatTest {

    private static final Instant FRIDAY_18_00 = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant MONDAY_9_00 = Instant.parse("2026-12-14T01:00:00Z");

    private final ChatWorld world = new ChatWorld();

    private ViewChatResponse sees(String account, String chatId) {
        return world.view.view(new ViewChatRequest(account, chatId));
    }

    private void says(String account, String text, String photo) {
        world.post.post(new PostMessageRequest(account, ChatWorld.RESERVATION, text, photo));
    }

    @Test
    @Tag("CHAT-2")
    void theCustomerAndTheProviderBothSeeTheMessagesInTheOrderTheyWereSent() {
        world.theCustomersSaturdayJobIsRequested();
        says(ChatWorld.AISYAH, "Hello Azman", null);
        world.clockMovesTo(FRIDAY_18_00);
        String key = world.uploadsAPhoto(ChatWorld.AZMAN, ChatWorld.RESERVATION);
        says(ChatWorld.AZMAN, null, key);

        ViewChatResponse byAisyah = sees(ChatWorld.AISYAH, ChatWorld.RESERVATION);
        ViewChatResponse byAzman = sees(ChatWorld.AZMAN, ChatWorld.RESERVATION);

        assertThat(byAisyah).isEqualTo(byAzman);
        assertThat(byAisyah.kind()).isEqualTo("RESERVATION");
        assertThat(byAisyah.reservationId()).isEqualTo("reservation-1");
        assertThat(byAisyah.customerId()).isEqualTo("aisyah-1");
        assertThat(byAisyah.providerId()).isEqualTo("kemas-home");
        assertThat(byAisyah.open()).isTrue();
        assertThat(byAisyah.readOnlyFrom()).isEqualTo(ChatWorld.SUNDAY_14_00);
        assertThat(byAisyah.messages()).extracting(ViewChatResponse.Line::author).containsExactly("CUSTOMER", "PROVIDER");
        assertThat(byAisyah.messages()).extracting(ViewChatResponse.Line::text).containsExactly("Hello Azman", "");
        assertThat(byAisyah.messages().get(1).photo()).isEqualTo("https://files.example/view/" + key);
        assertThat(byAisyah.messages().get(0).photo()).isNull();
        assertThat(byAisyah.messages().get(1).sentAt()).isEqualTo(FRIDAY_18_00);
    }

    @Test
    @Tag("CHAT-3")
    void theChatCarriesTheOffPlatformReminder() {
        world.theCustomersSaturdayJobIsRequested();

        assertThat(sees(ChatWorld.AISYAH, ChatWorld.RESERVATION).reminder()).isEqualTo(Chat.OFF_PLATFORM_REMINDER);
    }

    @Test
    @Tag("CHAT-5")
    void theCustomerCanReadSaturdaysChatOnMondayButItIsReadOnly() {
        world.theCustomersSaturdayJobIsRequested();
        says(ChatWorld.AZMAN, "We are on our way", null);
        world.clockMovesTo(MONDAY_9_00);

        ViewChatResponse chat = sees(ChatWorld.AISYAH, ChatWorld.RESERVATION);

        assertThat(chat.open()).isFalse();
        assertThat(chat.messages()).hasSize(1);
    }

    @Test
    @Tag("CHAT-1")
    void anEnquiryHasNoReservationAndNoEndAndIsSeenByBothSides() {
        String enquiry = world.startEnquiry.start(new StartEnquiryRequest(ChatWorld.AISYAH, ChatWorld.KEMAS_HOME)).chatId();

        ViewChatResponse byAzman = sees(ChatWorld.AZMAN, enquiry);

        assertThat(byAzman.kind()).isEqualTo("ENQUIRY");
        assertThat(byAzman.reservationId()).isNull();
        assertThat(byAzman.readOnlyFrom()).isNull();
        assertThat(byAzman.open()).isTrue();
    }

    @Test
    @Tag("CHAT-1")
    void anotherCustomerAndAnUnknownPersonAndAMissingChatAreAllNotFound() {
        world.theCustomersSaturdayJobIsRequested();

        assertThatThrownBy(() -> sees(ChatWorld.MEI, ChatWorld.RESERVATION)).isInstanceOf(ChatNotFound.class);
        assertThatThrownBy(() -> sees("GOOGLE:google-stranger", ChatWorld.RESERVATION)).isInstanceOf(ChatNotFound.class);
        assertThatThrownBy(() -> sees(ChatWorld.AISYAH, "nothing")).isInstanceOf(ChatNotFound.class);
    }
}
