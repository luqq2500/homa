package com.homa.chat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.domain.Chat.Kind;
import com.homa.chat.domain.Chat.Sender;
import com.homa.chat.domain.exception.RuleViolation;
import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ChatTest {

    private static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(com.homa.kernel.MalaysiaTime.ZONE).toInstant();
    }

    /** Aisyah's Saturday reservation: its Protection Window ends Sunday 14:00. */
    private static Chat saturdayChat() {
        return Chat.openForReservation("chat-1", "res-1", "aisyah", "kemas-home", at(13, 14, 0));
    }

    private static void assertRefused(String rule, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo(rule));
    }

    @Test
    @Tag("CHAT-1")
    void onlyCustomerCanStartChat() {
        Chat enquiry = Chat.startEnquiry("chat-0", "aisyah", "kemas-home");

        assertThat(enquiry.customerId()).isEqualTo("aisyah");
        assertThat(enquiry.providerId()).isEqualTo("kemas-home");
        assertThat(enquiry.kind()).isEqualTo(Kind.ENQUIRY);
        assertThat(enquiry.reservationId()).isNull();
        assertThat(enquiry.messages()).isEmpty();
        assertRefused("CHAT-1", () -> Chat.startEnquiry("chat-0", null, "kemas-home"));
        assertRefused("CHAT-1", () -> Chat.startEnquiry("chat-0", " ", "kemas-home"));
        assertRefused("CHAT-1", () -> Chat.openForReservation("chat-1", "res-1", null, "kemas-home", at(13, 14, 0)));
    }

    @Test
    @Tag("CHAT-1")
    void enquiryStaysOpenWhenReservationChatOpens() {
        // Aisyah asks Kemas Home about a ladder before reserving. When she reserves, a new chat opens; the Enquiry stays as it is.
        Chat enquiry = Chat.startEnquiry("chat-0", "aisyah", "kemas-home").send("m1", Sender.CUSTOMER, "Do you bring a ladder?", null, at(6, 9, 0));
        Chat reservationChat = saturdayChat();

        assertThat(reservationChat.id()).isNotEqualTo(enquiry.id());
        assertThat(reservationChat.kind()).isEqualTo(Kind.RESERVATION);
        assertThat(reservationChat.reservationId()).isEqualTo("res-1");
        assertThat(enquiry.isOpen(at(7, 20, 0))).isTrue();
        assertThat(enquiry.isOpen(at(20, 0, 0))).as("long after the Protection Window").isTrue();
        assertThat(enquiry.messages()).hasSize(1);
        assertThat(reservationChat.messages()).isEmpty();
    }

    @Test
    @Tag("CHAT-2")
    void reservationChatIsOpenFromRequestedUntilProtectionWindowEnds() {
        // Azman sends a photo of Siti and Nurul on Friday. Aisyah messages about a missed corner on Sunday morning.
        Chat chat = saturdayChat()
                .send("m1", Sender.PROVIDER, null, "photo-of-the-team", at(11, 15, 0))
                .send("m2", Sender.CUSTOMER, "You missed a corner", null, at(13, 9, 0));

        assertThat(chat.messages()).extracting(Chat.Message::id).containsExactly("m1", "m2");
        assertThat(chat.messages().get(0).mediaId()).isEqualTo("photo-of-the-team");
        assertThat(chat.messages().get(0).sender()).isEqualTo(Sender.PROVIDER);
        assertThat(chat.messages().get(1).text()).isEqualTo("You missed a corner");
        assertThat(chat.messages().get(1).sentAt()).isEqualTo(at(13, 9, 0));
        assertThat(chat.isOpen(at(7, 20, 0))).isTrue();
        assertThat(chat.isOpen(at(13, 13, 59))).isTrue();
    }

    @Test
    @Tag("CHAT-5")
    void becomesReadOnlyWhenProtectionWindowEnds() {
        // Aisyah can read Saturday's chat on Monday but not reply.
        Chat chat = saturdayChat().send("m1", Sender.CUSTOMER, "Hello", null, at(8, 9, 0));

        assertThat(chat.isOpen(at(13, 14, 0))).isFalse();
        assertRefused("CHAT-5", () -> chat.send("m2", Sender.CUSTOMER, "Late", null, at(13, 14, 0)));
        assertRefused("CHAT-5", () -> chat.send("m2", Sender.PROVIDER, "Late", null, at(14, 9, 0)));
        assertThat(chat.messages()).as("what was said can still be read").hasSize(1);
    }

    @Test
    @Tag("CHAT-5")
    void becomesReadOnlyAtOnceWhenReservationEndsBeforeStart() {
        Chat ended = saturdayChat().reservationEndedBeforeJobStart();

        assertThat(ended.endedBeforeJobStart()).isTrue();
        assertThat(ended.isOpen(at(8, 9, 0))).isFalse();
        assertRefused("CHAT-5", () -> ended.send("m1", Sender.CUSTOMER, "Hello", null, at(8, 9, 0)));
    }

    @Test
    @Tag("CHAT-5")
    void aMessageHasATextOrAPhoto() {
        assertThatThrownBy(() -> saturdayChat().send("m1", Sender.CUSTOMER, " ", null, at(8, 9, 0))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> saturdayChat().send("m1", Sender.CUSTOMER, null, null, at(8, 9, 0))).isInstanceOf(IllegalArgumentException.class);
        assertThat(saturdayChat().send("m1", Sender.CUSTOMER, null, "photo", at(8, 9, 0)).messages()).hasSize(1);
        assertThat(saturdayChat().send("m1", Sender.CUSTOMER, "text", null, at(8, 9, 0)).messages()).hasSize(1);
    }

    @Test
    @Tag("CHAT-3")
    void everyChatCarriesTheOffPlatformReminderCode() {
        assertThat(Chat.OFF_PLATFORM_REMINDER).isEqualTo("OFF_PLATFORM_NOT_PROTECTED");
    }

    @Test
    @Tag("Compliance list")
    void anOpenReportIsCountedAndAnonymisingClearsWhatWasSaid() {
        Chat chat = saturdayChat().send("m1", Sender.CUSTOMER, "Hello", null, at(8, 9, 0)).send("m2", Sender.PROVIDER, null, "photo", at(8, 9, 5));

        assertThat(chat.reportOpened().reportOpened().openReports()).isEqualTo(2);
        assertThat(chat.reportOpened().reportResolved().openReports()).isZero();
        assertThat(chat.reportResolved().openReports()).isZero();
        Chat cleared = chat.anonymise();
        assertThat(cleared.messages()).isEmpty();
        assertThat(cleared.anonymised()).isTrue();
        assertThat(cleared.id()).isEqualTo("chat-1");
        assertThat(cleared.reservationId()).isEqualTo("res-1");
        assertThat(cleared.customerId()).isEqualTo("aisyah");
        assertThat(cleared.providerId()).isEqualTo("kemas-home");
        assertThat(cleared.kind()).isEqualTo(Kind.RESERVATION);
        assertThat(cleared.protectionWindowEnd()).isEqualTo(at(13, 14, 0));
    }

    @Test
    @Tag("CHAT-2")
    void sendingKeepsTheRestOfTheChatAsItWas() {
        Chat ended = saturdayChat().reportOpened();

        Chat sent = ended.send("m1", Sender.CUSTOMER, "Hello", null, at(8, 9, 0));

        assertThat(sent.openReports()).isEqualTo(1);
        assertThat(sent.protectionWindowEnd()).isEqualTo(at(13, 14, 0));
        assertThat(sent.anonymised()).isFalse();
        assertThat(sent.reservationEndedBeforeJobStart().messages()).hasSize(1);
        assertThat(sent.reservationEndedBeforeJobStart().openReports()).isEqualTo(1);
    }
}
