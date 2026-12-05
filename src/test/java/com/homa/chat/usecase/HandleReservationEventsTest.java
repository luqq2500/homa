package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.domain.ChatKind;
import com.homa.chat.domain.exception.ChatRuleViolation;
import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.chat.usecase.exception.ChatNotFound;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The events from Reservation: a Requested reservation opens its chat, and one that ends before its job start closes it. */
class HandleReservationEventsTest {

    private static final Instant FRIDAY_18_00 = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant SATURDAY_10_30 = Instant.parse("2026-12-12T02:30:00Z");
    private static final Instant SUNDAY_10_00 = Instant.parse("2026-12-13T02:00:00Z");

    private final ChatWorld world = new ChatWorld();

    private Chat chat() {
        return world.chats.find(new ChatId(ChatWorld.RESERVATION)).orElseThrow();
    }

    @Test
    @Tag("CHAT-2")
    void aRequestedReservationOpensItsChatBetweenTheCustomerAndTheProviderUntilTheWindowEnds() {
        world.theCustomersSaturdayJobIsRequested();

        Chat chat = chat();

        assertThat(chat.kind()).isEqualTo(ChatKind.RESERVATION);
        assertThat(chat.customer().value()).isEqualTo("aisyah-1");
        assertThat(chat.provider().value()).isEqualTo("kemas-home");
        assertThat(chat.readOnlyFrom()).contains(ChatWorld.SUNDAY_14_00);
        assertThat(chat.isOpen(world.clock.instant())).isTrue();
    }

    @Test
    @Tag("CHAT-1")
    void reservingOpensANewChatAndLeavesTheEnquiryOpen() {
        String enquiry = world.startEnquiry.start(new StartEnquiryRequest(ChatWorld.AISYAH, ChatWorld.KEMAS_HOME)).chatId();
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, enquiry, "Do you bring a ladder?", null));

        world.theCustomersSaturdayJobIsRequested();

        assertThat(world.chats.count()).isEqualTo(2);
        Chat theEnquiry = world.chats.find(new ChatId(enquiry)).orElseThrow();
        assertThat(theEnquiry.kind()).isEqualTo(ChatKind.ENQUIRY);
        assertThat(theEnquiry.messages()).hasSize(1);
        assertThat(theEnquiry.isOpen(SUNDAY_10_00.plusSeconds(86_400 * 30L))).isTrue();
        assertThat(chat().messages()).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void toldTwiceTheReservationOpensOneChatAndKeepsItsMessages() {
        world.theCustomersSaturdayJobIsRequested();
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Hello", null));

        world.theCustomersSaturdayJobIsRequested();

        assertThat(world.chats.count()).isEqualTo(1);
        assertThat(chat().messages()).hasSize(1);
    }

    @Test
    @Tag("CHAT-5")
    void chatIsReadOnlyWhenTheReservationEndsBeforeItsStart() {
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(FRIDAY_18_00);

        world.theCustomersSaturdayJobEnds(true);

        assertThat(chat().readOnlyFrom()).contains(FRIDAY_18_00);
        assertThatThrownBy(() -> world.post.post(new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Why?", null)))
                .isInstanceOf(ChatRuleViolation.class);
    }

    @Test
    @Tag("CHAT-5")
    void aReservationStoppedAfterTheJobStartedKeepsItsChatOpenUntilTheWindowEnds() {
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(SATURDAY_10_30);

        world.theCustomersSaturdayJobEnds(false);

        assertThat(chat().readOnlyFrom()).contains(ChatWorld.SUNDAY_14_00);
        assertThat(world.post
                        .post(new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "What happened?", null))
                        .text())
                .isEqualTo("What happened?");
    }

    @Test
    @Tag("CHAT-5")
    void aReservationThatEndsBeforeItsChatWasOpenedIsNotHandledSoItIsDeliveredAgain() {
        assertThatThrownBy(() -> world.theCustomersSaturdayJobEnds(true))
                .isInstanceOf(ChatNotFound.class)
                .hasMessage("The chat of reservation reservation-1 is not opened yet");
        assertThat(world.chats.count()).isZero();
    }
}
