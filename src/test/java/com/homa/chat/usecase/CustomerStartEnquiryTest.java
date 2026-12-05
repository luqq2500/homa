package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.chat.usecase.dto.StartEnquiryResponse;
import com.homa.chat.usecase.exception.CustomerNotRegistered;
import com.homa.chat.usecase.exception.ProviderNotFound;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Aisyah asks Kemas Home about a ladder before she reserves. */
class CustomerStartEnquiryTest {

    private final ChatWorld world = new ChatWorld();

    private StartEnquiryResponse asks(String account) {
        return world.startEnquiry.start(new StartEnquiryRequest(account, ChatWorld.KEMAS_HOME));
    }

    @Test
    @Tag("CHAT-1")
    void theCustomerStartsAnEnquiryWithTheProviderThatIsOpen() {
        StartEnquiryResponse enquiry = asks(ChatWorld.AISYAH);

        assertThat(enquiry.kind()).isEqualTo("ENQUIRY");
        assertThat(enquiry.open()).isTrue();
        assertThat(enquiry.chatId()).isNotBlank();
        assertThat(world.chats.count()).isEqualTo(1);
    }

    @Test
    @Tag("CHAT-3")
    void theEnquiryCarriesTheOffPlatformReminder() {
        assertThat(asks(ChatWorld.AISYAH).reminder()).isEqualTo(Chat.OFF_PLATFORM_REMINDER);
    }

    @Test
    @Tag("CHAT-1")
    void askingAgainReturnsTheEnquiryTheCustomerAlreadyHasWithTheProvider() {
        StartEnquiryResponse first = asks(ChatWorld.AISYAH);

        StartEnquiryResponse second = asks(ChatWorld.AISYAH);

        assertThat(second.chatId()).isEqualTo(first.chatId());
        assertThat(world.chats.count()).isEqualTo(1);
    }

    @Test
    @Tag("CHAT-1")
    void anotherCustomerHasAnEnquiryOfHerOwnWithTheProvider() {
        StartEnquiryResponse aisyahs = asks(ChatWorld.AISYAH);

        StartEnquiryResponse meis = asks(ChatWorld.MEI);

        assertThat(meis.chatId()).isNotEqualTo(aisyahs.chatId());
        assertThat(world.chats.count()).isEqualTo(2);
    }

    @Test
    @Tag("CHAT-1")
    void anEnquiryStaysOpenForMonths() {
        asks(ChatWorld.AISYAH);
        world.clockMovesTo(Instant.parse("2027-06-01T00:00:00Z"));

        assertThat(asks(ChatWorld.AISYAH).open()).isTrue();
    }

    @Test
    @Tag("CHAT-1")
    void providerCannotStartAChat() {
        assertThatThrownBy(() -> asks(ChatWorld.AZMAN))
                .isInstanceOf(CustomerNotRegistered.class)
                .hasMessage("Register as a customer before you start a chat");
        assertThat(world.chats.count()).isZero();
    }

    @Test
    @Tag("CHAT-1")
    void aProviderThatIsNotKnownCannotBeAsked() {
        assertThatThrownBy(() -> world.startEnquiry.start(new StartEnquiryRequest(ChatWorld.AISYAH, "nobody")))
                .isInstanceOf(ProviderNotFound.class)
                .hasMessage("There is no provider nobody to ask");
    }

    @Test
    @Tag("CHAT-1")
    void aProviderThatCannotBeReservedAnyMoreCannotBeAsked() {
        world.clockMovesTo(Instant.parse("2026-12-08T12:00:00Z"));
        world.theProviderAnnounces(false, world.clock.instant());

        assertThatThrownBy(() -> asks(ChatWorld.AISYAH)).isInstanceOf(ProviderNotFound.class);
    }
}
