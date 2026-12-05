package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.ListChatsRequest;
import com.homa.chat.usecase.dto.ListChatsResponse;
import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Aisyah finds her Enquiry and her reservation chat, and Azman finds what was asked of Kemas Home. */
class PartyListChatsTest {

    private static final Instant TUESDAY_9_00 = Instant.parse("2026-12-08T01:00:00Z");
    private static final Instant WEDNESDAY_9_00 = Instant.parse("2026-12-09T01:00:00Z");
    private static final Instant MONDAY_9_00 = Instant.parse("2026-12-14T01:00:00Z");

    private final ChatWorld world = new ChatWorld();

    private ListChatsResponse chatsOf(String account) {
        return world.list.list(new ListChatsRequest(account));
    }

    private String asksKemasHome(String account) {
        return world.startEnquiry.start(new StartEnquiryRequest(account, ChatWorld.KEMAS_HOME)).chatId();
    }

    @Test
    @Tag("CHAT-1")
    void theProviderFindsTheEnquiriesTheCustomerAndAnotherCustomerStarted() {
        asksKemasHome(ChatWorld.AISYAH);
        asksKemasHome(ChatWorld.MEI);

        assertThat(chatsOf(ChatWorld.AZMAN).chats()).hasSize(2);
        assertThat(chatsOf(ChatWorld.AISYAH).chats()).hasSize(1);
    }

    @Test
    @Tag("CHAT-1")
    void theCustomerSeesHerEnquiryAndTheChatOfHerReservationWithTheLatestMessageFirst() {
        String enquiry = asksKemasHome(ChatWorld.AISYAH);
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(TUESDAY_9_00);
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, enquiry, "Ladder?", null));
        world.clockMovesTo(WEDNESDAY_9_00);
        world.post.post(new PostMessageRequest(ChatWorld.AZMAN, ChatWorld.RESERVATION, "See you Saturday", null));

        ListChatsResponse chats = chatsOf(ChatWorld.AISYAH);

        assertThat(chats.chats()).extracting(ListChatsResponse.Entry::chatId).containsExactly("reservation-1", enquiry);
        assertThat(chats.chats().get(0).kind()).isEqualTo("RESERVATION");
        assertThat(chats.chats().get(0).reservationId()).isEqualTo("reservation-1");
        assertThat(chats.chats().get(0).lastMessageAt()).isEqualTo(WEDNESDAY_9_00);
        assertThat(chats.chats().get(1).kind()).isEqualTo("ENQUIRY");
        assertThat(chats.chats().get(1).reservationId()).isNull();
        assertThat(chats.chats().get(1).lastMessageAt()).isEqualTo(TUESDAY_9_00);
    }

    @Test
    @Tag("CHAT-1")
    void aChatWithoutAMessageComesLast() {
        asksKemasHome(ChatWorld.AISYAH);
        world.theCustomersSaturdayJobIsRequested();
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Hello", null));

        ListChatsResponse chats = chatsOf(ChatWorld.AISYAH);

        assertThat(chats.chats().get(0).chatId()).isEqualTo("reservation-1");
        assertThat(chats.chats().get(1).lastMessageAt()).isNull();
    }

    @Test
    @Tag("CHAT-5")
    void aChatThatIsReadOnlyIsListedAsNotOpen() {
        world.theCustomersSaturdayJobIsRequested();
        asksKemasHome(ChatWorld.AISYAH);
        world.clockMovesTo(MONDAY_9_00);

        ListChatsResponse chats = chatsOf(ChatWorld.AISYAH);

        assertThat(chats.chats()).extracting(ListChatsResponse.Entry::open).containsExactlyInAnyOrder(false, true);
    }

    @Test
    @Tag("CHAT-3")
    void theListCarriesTheOffPlatformReminder() {
        assertThat(chatsOf(ChatWorld.AISYAH).reminder()).isEqualTo(Chat.OFF_PLATFORM_REMINDER);
    }

    @Test
    @Tag("CHAT-1")
    void someoneWhoIsNeitherACustomerNorAProviderHasNoChats() {
        asksKemasHome(ChatWorld.AISYAH);

        assertThat(chatsOf("GOOGLE:google-stranger").chats()).isEmpty();
    }
}
