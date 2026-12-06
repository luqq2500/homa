package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.ReadChatEvidenceRequest;
import com.homa.chat.usecase.dto.ReadChatEvidenceResponse;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.chat.usecase.exception.ChatNotFound;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Support reads Saturday's messages to check when the team arrived. */
class SupportReadChatTest {

    private static final Instant SATURDAY_9_50 = Instant.parse("2026-12-12T01:50:00Z");
    private static final Instant MONDAY_9_00 = Instant.parse("2026-12-14T01:00:00Z");

    private final ChatWorld world = new ChatWorld();

    private ReadChatEvidenceResponse support(String reservationId) {
        return world.evidence.read(new ReadChatEvidenceRequest(reservationId));
    }

    @Test
    @Tag("CHAT-4")
    void supportCanReadAReservationChat() {
        world.theCustomersSaturdayJobIsRequested();
        world.clockMovesTo(SATURDAY_9_50);
        world.post.post(new PostMessageRequest(ChatWorld.AZMAN, ChatWorld.RESERVATION, "We have arrived at the gate", null));
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Coming down", null));

        ReadChatEvidenceResponse evidence = support(ChatWorld.RESERVATION);

        assertThat(evidence.chatId()).isEqualTo("reservation-1");
        assertThat(evidence.reservationId()).isEqualTo("reservation-1");
        assertThat(evidence.customerId()).isEqualTo("aisyah-1");
        assertThat(evidence.providerId()).isEqualTo("kemas-home");
        assertThat(evidence.open()).isTrue();
        assertThat(evidence.messages()).extracting(ReadChatEvidenceResponse.Line::text)
                .containsExactly("We have arrived at the gate", "Coming down");
        assertThat(evidence.messages()).extracting(ReadChatEvidenceResponse.Line::author)
                .containsExactly("PROVIDER", "CUSTOMER");
        assertThat(evidence.messages().get(0).sentAt()).isEqualTo(SATURDAY_9_50);
        assertThat(evidence.messages().get(0).photo()).isNull();
    }

    @Test
    @Tag("CHAT-4")
    void supportStillReadsTheChatAfterItTurnedReadOnly() {
        world.theCustomersSaturdayJobIsRequested();
        String key = world.uploadsAPhoto(ChatWorld.AISYAH, ChatWorld.RESERVATION);
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "Hello", key));
        world.clockMovesTo(MONDAY_9_00);

        ReadChatEvidenceResponse evidence = support(ChatWorld.RESERVATION);

        assertThat(evidence.open()).isFalse();
        assertThat(evidence.messages()).hasSize(1);
        assertThat(evidence.messages().get(0).photo()).isEqualTo("https://files.example/view/" + key);
    }

    @Test
    @Tag("CHAT-3")
    void theEvidenceCarriesTheOffPlatformReminder() {
        world.theCustomersSaturdayJobIsRequested();

        assertThat(support(ChatWorld.RESERVATION).reminder()).isEqualTo(Chat.OFF_PLATFORM_REMINDER);
    }

    @Test
    @Tag("CHAT-4")
    void anEnquiryIsNotAReservationsEvidenceAndAMissingChatIsNotFound() {
        String enquiry = world.startEnquiry.start(new StartEnquiryRequest(ChatWorld.AISYAH, ChatWorld.KEMAS_HOME)).chatId();

        assertThatThrownBy(() -> support(enquiry))
                .isInstanceOf(ChatNotFound.class)
                .hasMessage("There is no chat for reservation " + enquiry);
        assertThatThrownBy(() -> support("nothing")).isInstanceOf(ChatNotFound.class);
    }
}
