package com.homa.chat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.domain.exception.ChatRuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Aisyah and Kemas Home. Her Saturday job is 10:00 to 14:00, so its Protection Window ends on Sunday at 14:00. Times are
 * in UTC, and Malaysia is eight hours ahead.
 */
class ChatTest {

    private static final CustomerId AISYAH = new CustomerId("aisyah-1");
    private static final ProviderId KEMAS_HOME = new ProviderId("kemas-home");
    private static final Instant MONDAY_20_00 = Instant.parse("2026-12-07T12:00:00Z");
    private static final Instant FRIDAY_18_00 = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant SATURDAY_10_00 = Instant.parse("2026-12-12T02:00:00Z");
    private static final Instant SUNDAY_10_00 = Instant.parse("2026-12-13T02:00:00Z");
    private static final Instant SUNDAY_14_00 = Instant.parse("2026-12-13T06:00:00Z");
    private static final Instant MONDAY_9_00 = Instant.parse("2026-12-14T01:00:00Z");

    private static Chat saturdaysChat() {
        return Chat.forReservation("reservation-1", AISYAH, KEMAS_HOME, SUNDAY_14_00);
    }

    // CHAT-1: who starts a chat, and which chats there are

    @Test
    @Tag("CHAT-1")
    void aCustomerStartsAnEnquiryWithAProviderThatHasNoReservation() {
        Chat enquiry = Chat.enquiry(AISYAH, KEMAS_HOME);

        assertThat(enquiry.kind()).isEqualTo(ChatKind.ENQUIRY);
        assertThat(enquiry.customer()).isEqualTo(AISYAH);
        assertThat(enquiry.provider()).isEqualTo(KEMAS_HOME);
        assertThat(enquiry.reservationId()).isEmpty();
        assertThat(enquiry.messages()).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void everyEnquiryHasItsOwnName() {
        assertThat(Chat.enquiry(AISYAH, KEMAS_HOME).id()).isNotEqualTo(Chat.enquiry(AISYAH, KEMAS_HOME).id());
    }

    @Test
    @Tag("CHAT-1")
    void anEnquiryStaysOpenForYears() {
        Chat enquiry = Chat.enquiry(AISYAH, KEMAS_HOME);

        assertThat(enquiry.isOpen(MONDAY_20_00)).isTrue();
        assertThat(enquiry.isOpen(MONDAY_20_00.plus(Duration.ofDays(1000)))).isTrue();
        assertThat(enquiry.readOnlyFrom()).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void aReservationStartsItsOwnChatNamedAfterItWhileTheEnquiryIsUntouched() {
        Chat enquiry = Chat.enquiry(AISYAH, KEMAS_HOME);
        enquiry.post(Party.CUSTOMER, "Do you bring a ladder?", Optional.empty(), MONDAY_20_00);

        Chat reservation = saturdaysChat();

        assertThat(reservation.id()).isEqualTo(new ChatId("reservation-1"));
        assertThat(reservation.id()).isNotEqualTo(enquiry.id());
        assertThat(reservation.kind()).isEqualTo(ChatKind.RESERVATION);
        assertThat(reservation.reservationId()).contains("reservation-1");
        assertThat(reservation.messages()).isEmpty();
        assertThat(enquiry.messages()).hasSize(1);
        assertThat(enquiry.isOpen(SUNDAY_14_00)).isTrue();
    }

    @Test
    @Tag("CHAT-1")
    void anEnquiryDoesNotEndWithAReservation() {
        Chat enquiry = Chat.enquiry(AISYAH, KEMAS_HOME);

        assertThatThrownBy(() -> enquiry.reservationEnded(true, MONDAY_20_00))
                .isInstanceOf(ChatRuleViolation.class)
                .hasMessage("Only a reservation chat follows its reservation");
    }

    @Test
    @Tag("CHAT-1")
    void aReservationChatNeedsItsReservationAndWhenItsWindowEnds() {
        assertThatThrownBy(() -> Chat.forReservation(null, AISYAH, KEMAS_HOME, SUNDAY_14_00))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Chat.forReservation(" ", AISYAH, KEMAS_HOME, SUNDAY_14_00))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Chat.forReservation("reservation-1", AISYAH, KEMAS_HOME, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // CHAT-2: a reservation's chat is open until the Protection Window ends

    @Test
    @Tag("CHAT-2")
    void theProviderSendsAPhotoOfTheHelpersOnFridayAndTheCustomerWritesAboutAMissedCornerOnSunday() {
        Chat chat = saturdaysChat();

        Message photo = chat.post(Party.PROVIDER, "", Optional.of("chat/siti-and-nurul.jpg"), FRIDAY_18_00);
        Message corner = chat.post(Party.CUSTOMER, "You missed a corner by the fridge", Optional.empty(), SUNDAY_10_00);

        assertThat(chat.messages()).containsExactly(photo, corner);
        assertThat(photo.author()).isEqualTo(Party.PROVIDER);
        assertThat(photo.photo()).contains("chat/siti-and-nurul.jpg");
        assertThat(corner.sentAt()).isEqualTo(SUNDAY_10_00);
    }

    @Test
    @Tag("CHAT-2")
    void theChatIsOpenFromTheMomentTheReservationIsRequested() {
        Chat chat = saturdaysChat();

        assertThat(chat.isOpen(MONDAY_20_00)).isTrue();
        assertThat(chat.post(Party.CUSTOMER, "Hello Azman", Optional.empty(), MONDAY_20_00).text())
                .isEqualTo("Hello Azman");
    }

    @Test
    @Tag("CHAT-2")
    void reservationChatIsOpenFromRequestedToTheWindowEnd() {
        Chat chat = saturdaysChat();

        assertThat(chat.isOpen(FRIDAY_18_00)).isTrue();
        assertThat(chat.post(Party.PROVIDER, "On our way", Optional.empty(), FRIDAY_18_00)).isNotNull();
        assertThat(chat.isOpen(SUNDAY_14_00.minusSeconds(60))).isTrue();
        assertThat(chat.isOpen(SUNDAY_14_00.minusSeconds(1))).isTrue();
        assertThat(chat.readOnlyFrom()).contains(SUNDAY_14_00);
    }

    // CHAT-3: every chat reminds both sides

    @Test
    @Tag("CHAT-3")
    void theReminderSaysPaymentsAndArrangementsOutsideHomaAreNotProtected() {
        assertThat(Chat.OFF_PLATFORM_REMINDER)
                .isEqualTo("Payments and arrangements made outside Homa are not protected by Homa.");
    }

    // CHAT-5: read-only

    @Test
    @Tag("CHAT-5")
    void theCustomerCanReadSaturdaysChatOnMondayButNotReply() {
        Chat chat = saturdaysChat();
        chat.post(Party.PROVIDER, "We are on our way", Optional.empty(), SATURDAY_10_00);

        assertThat(chat.isOpen(MONDAY_9_00)).isFalse();
        assertThatThrownBy(() -> chat.post(Party.CUSTOMER, "Thank you", Optional.empty(), MONDAY_9_00))
                .isInstanceOf(ChatRuleViolation.class)
                .hasMessage("This chat is read-only, so no new messages can be sent");
        assertThat(chat.messages()).hasSize(1);
    }

    @Test
    @Tag("CHAT-5")
    void chatIsReadOnlyOnceTheWindowEnds() {
        Chat chat = saturdaysChat();

        assertThat(chat.isOpen(SUNDAY_14_00)).isFalse();
        assertThatThrownBy(() -> chat.post(Party.CUSTOMER, "One more thing", Optional.empty(), SUNDAY_14_00))
                .isInstanceOf(ChatRuleViolation.class);
        assertThat(chat.isOpen(SUNDAY_14_00.plus(java.time.Duration.ofDays(1)))).isFalse();
        assertThatThrownBy(() -> chat.post(
                        Party.PROVIDER, "Sorry", Optional.empty(), SUNDAY_14_00.plus(java.time.Duration.ofDays(1))))
                .isInstanceOf(ChatRuleViolation.class);
    }

    @Test
    @Tag("CHAT-5")
    void aReservationThatEndsBeforeItsJobStartsClosesItsChatAtOnce() {
        Chat chat = saturdaysChat();

        chat.reservationEnded(true, FRIDAY_18_00);

        assertThat(chat.isOpen(FRIDAY_18_00)).isFalse();
        assertThat(chat.isOpen(FRIDAY_18_00.minusSeconds(1))).isTrue();
        assertThat(chat.readOnlyFrom()).contains(FRIDAY_18_00);
        assertThatThrownBy(() -> chat.post(Party.CUSTOMER, "Why?", Optional.empty(), FRIDAY_18_00.plusSeconds(60)))
                .isInstanceOf(ChatRuleViolation.class);
    }

    @Test
    @Tag("CHAT-5")
    void chatStaysOpenAfterACancellationDuringTheJob() {
        Chat chat = saturdaysChat();

        chat.reservationEnded(false, SATURDAY_10_00.plusSeconds(1800));

        assertThat(chat.isOpen(SUNDAY_10_00)).isTrue();
        assertThat(chat.readOnlyFrom()).contains(SUNDAY_14_00);
    }

    @Test
    @Tag("CHAT-5")
    void aReservationThatEndsBeforeItsJobStartsDoesNotReopenAChatThatAlreadyClosed() {
        Chat chat = saturdaysChat();

        chat.reservationEnded(true, MONDAY_9_00);

        assertThat(chat.readOnlyFrom()).contains(SUNDAY_14_00);
        assertThat(chat.isOpen(MONDAY_9_00)).isFalse();
    }

    // Messages

    @Test
    @Tag("CHAT-2")
    void aMessageNeedsWordsOrAPhoto() {
        assertThatThrownBy(() -> new Message(Party.CUSTOMER, "   ", Optional.empty(), MONDAY_20_00))
                .isInstanceOf(ChatRuleViolation.class)
                .hasMessage("A message needs some words or a photo");
        assertThatThrownBy(() -> new Message(Party.CUSTOMER, null, null, MONDAY_20_00))
                .isInstanceOf(ChatRuleViolation.class);
        assertThatThrownBy(() -> new Message(Party.CUSTOMER, "", Optional.of(" "), MONDAY_20_00))
                .isInstanceOf(ChatRuleViolation.class);
    }

    @Test
    @Tag("CHAT-2")
    void aMessageWithOnlyAPhotoHasNoWordsAndOneWithOnlyWordsHasNoPhoto() {
        Message photo = new Message(Party.PROVIDER, null, Optional.of("chat/door.jpg"), MONDAY_20_00);
        Message words = new Message(Party.CUSTOMER, "  Hello  ", null, MONDAY_20_00);

        assertThat(photo.text()).isEmpty();
        assertThat(photo.photo()).contains("chat/door.jpg");
        assertThat(words.text()).isEqualTo("Hello");
        assertThat(words.photo()).isEmpty();
    }

    @Test
    @Tag("CHAT-2")
    void aMessageNeedsAnAuthorAndATime() {
        assertThatThrownBy(() -> new Message(null, "Hello", Optional.empty(), MONDAY_20_00))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Message(Party.CUSTOMER, "Hello", Optional.empty(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // Who is in the chat

    @Test
    @Tag("CHAT-1")
    void theCustomerSpeaksForTheCustomerSideAndTheProviderForTheProviderSide() {
        Chat chat = saturdaysChat();

        assertThat(chat.partyOf(Optional.of(AISYAH), Optional.empty())).contains(Party.CUSTOMER);
        assertThat(chat.partyOf(Optional.empty(), Optional.of(KEMAS_HOME))).contains(Party.PROVIDER);
    }

    @Test
    @Tag("CHAT-1")
    void someoneElseIsNotInTheChat() {
        Chat chat = saturdaysChat();

        assertThat(chat.partyOf(Optional.of(new CustomerId("mei-1")), Optional.of(new ProviderId("other"))))
                .isEmpty();
        assertThat(chat.partyOf(Optional.empty(), Optional.empty())).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void aCustomerWhoIsAlsoTheProviderSpeaksAsTheCustomer() {
        Chat chat = saturdaysChat();

        assertThat(chat.partyOf(Optional.of(AISYAH), Optional.of(KEMAS_HOME))).contains(Party.CUSTOMER);
    }

    @Test
    @Tag("CHAT-1")
    void aChatKeepsWhatItWasRestoredWith() {
        Message hello = new Message(Party.CUSTOMER, "Hello", Optional.empty(), MONDAY_20_00);
        Chat restored = Chat.restore(
                new ChatId("reservation-1"),
                ChatKind.RESERVATION,
                AISYAH,
                KEMAS_HOME,
                "reservation-1",
                SUNDAY_14_00,
                java.util.List.of(hello),
                4);

        assertThat(restored.messages()).containsExactly(hello);
        assertThat(restored.version()).isEqualTo(4);
        assertThat(restored.readOnlyFrom()).contains(SUNDAY_14_00);
    }

    @Test
    @Tag("CHAT-1")
    void theIdsNeedAValue() {
        assertThatThrownBy(() -> new ChatId(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChatId(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomerId("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomerId(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProviderId("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ProviderId(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
