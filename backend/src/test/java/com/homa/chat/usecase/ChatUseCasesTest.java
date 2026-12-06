package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.exception.RuleViolation;
import com.homa.chat.usecase.dto.ChatAnonymisationRequest;
import com.homa.chat.usecase.dto.EnquiryStartRequest;
import com.homa.chat.usecase.dto.MessageSendRequest;
import com.homa.chat.usecase.dto.MessagesRequest;
import com.homa.chat.usecase.dto.MyChatsRequest;
import com.homa.chat.usecase.dto.SupportChatReadRequest;
import com.homa.chat.usecase.exception.ChatNotFound;
import com.homa.chat.usecase.exception.NotInThisChat;
import com.homa.chat.usecase.ie.HandleCustomerDeletedIE;
import com.homa.chat.usecase.ie.HandleReportOpenedIE;
import com.homa.chat.usecase.ie.HandleReportResolvedIE;
import com.homa.chat.usecase.ie.HandleReservationEndedIE;
import com.homa.chat.usecase.ie.HandleReservationRequestedIE;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.ie.events.CustomerDeletedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.kernel.MalaysiaTime;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ChatUseCasesTest {

    private static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(MalaysiaTime.ZONE).toInstant();
    }

    private Instant now = at(8, 9, 0);
    private final Clock clock = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    private final Map<String, Chat> stored = new LinkedHashMap<>();
    private final ChatRepository chats = new ChatRepository() {
        @Override
        public void save(Chat chat) {
            stored.put(chat.id(), chat);
        }

        @Override
        public Optional<Chat> find(String chatId) {
            return Optional.ofNullable(stored.get(chatId));
        }

        @Override
        public Optional<Chat> findEnquiry(String customerId, String providerId) {
            return stored.values().stream()
                    .filter(c -> c.kind() == Chat.Kind.ENQUIRY && c.customerId().equals(customerId) && c.providerId().equals(providerId))
                    .findFirst();
        }

        @Override
        public Optional<Chat> findByReservation(String reservationId) {
            return stored.values().stream().filter(c -> reservationId.equals(c.reservationId())).findFirst();
        }

        @Override
        public List<Chat> ofCustomer(String customerId) {
            return stored.values().stream().filter(c -> customerId.equals(c.customerId())).toList();
        }

        @Override
        public List<Chat> ofProvider(String providerId) {
            return stored.values().stream().filter(c -> providerId.equals(c.providerId())).toList();
        }

        @Override
        public List<Chat> reservationChatsWithWindowOverBy(Instant moment) {
            return stored.values().stream()
                    .filter(c -> c.kind() == Chat.Kind.RESERVATION && !c.anonymised() && !c.protectionWindowEnd().isAfter(moment))
                    .toList();
        }
    };

    private ReservationRequestedIE saturdayRequested() {
        return new ReservationRequestedIE(UUID.randomUUID(), at(7, 20, 0), "res-1", "aisyah", "kemas-home",
                new TimeInterval(at(12, 10, 0), at(12, 14, 0)), at(13, 14, 0), false);
    }

    private String reservationChat() {
        new HandleReservationRequestedIE(chats).handle(saturdayRequested());
        return chats.findByReservation("res-1").orElseThrow().id();
    }

    private ReservationEndedIE ended(boolean beforeStart) {
        return new ReservationEndedIE(UUID.randomUUID(), at(9, 12, 0), "res-1", "aisyah", "kemas-home", "CANCELLED", "CANCELLED_BY_CUSTOMER",
                Money.ofSen(22000), Money.ofSen(0), beforeStart, new TimeInterval(at(12, 10, 0), at(12, 14, 0)), at(13, 14, 0));
    }

    // ---- starting chats (CHAT-1, CHAT-2) ------------------------------------------------------------------------

    @Test
    @Tag("CHAT-1")
    @Tag("CHAT-3")
    void signedInCustomerStartsEnquiry() {
        // Aisyah asks Kemas Home about a ladder before reserving.
        var response = new StartEnquiry(chats).start(new EnquiryStartRequest("aisyah", "kemas-home"));

        Chat enquiry = stored.get(response.chatId());
        assertThat(enquiry.kind()).isEqualTo(Chat.Kind.ENQUIRY);
        assertThat(enquiry.customerId()).isEqualTo("aisyah");
        assertThat(enquiry.providerId()).isEqualTo("kemas-home");
        assertThat(response.reminder()).isEqualTo(Chat.OFF_PLATFORM_REMINDER);
    }

    @Test
    @Tag("CHAT-1")
    void anEnquiryStaysTheOneEnquiryBetweenTheTwo() {
        StartEnquiry starter = new StartEnquiry(chats);

        String first = starter.start(new EnquiryStartRequest("aisyah", "kemas-home")).chatId();
        String again = starter.start(new EnquiryStartRequest("aisyah", "kemas-home")).chatId();
        String other = starter.start(new EnquiryStartRequest("aisyah", "other-provider")).chatId();

        assertThat(again).isEqualTo(first);
        assertThat(other).isNotEqualTo(first);
        assertThat(stored).hasSize(2);
    }

    @Test
    @Tag("CHAT-2")
    void opensReservationChat() {
        new StartEnquiry(chats).start(new EnquiryStartRequest("aisyah", "kemas-home"));

        new HandleReservationRequestedIE(chats).handle(saturdayRequested());
        new HandleReservationRequestedIE(chats).handle(saturdayRequested());

        assertThat(stored.values()).extracting(Chat::kind).containsExactly(Chat.Kind.ENQUIRY, Chat.Kind.RESERVATION);
        Chat chat = chats.findByReservation("res-1").orElseThrow();
        assertThat(chat.customerId()).isEqualTo("aisyah");
        assertThat(chat.providerId()).isEqualTo("kemas-home");
        assertThat(chat.protectionWindowEnd()).isEqualTo(at(13, 14, 0));
        assertThat(chat.isOpen(at(8, 9, 0))).isTrue();
    }

    // ---- messages (CHAT-3, CHAT-5) --------------------------------------------------------------------------------

    private SendMessage sender() {
        return new SendMessage(chats, clock);
    }

    private ViewMessages viewer() {
        return new ViewMessages(chats, clock);
    }

    @Test
    @Tag("CHAT-3")
    void everyChatResponseCarriesOffPlatformReminder() {
        // Kemas Home offers a cash discount: the reminder shows a cash job wouldn't be covered.
        String chatId = reservationChat();

        var sent = sender().send(new MessageSendRequest(chatId, "PROVIDER", "kemas-home", "Cash gets you 10% off", null));
        var viewed = viewer().view(new MessagesRequest(chatId, "aisyah"));

        assertThat(sent.reminder()).isEqualTo("OFF_PLATFORM_NOT_PROTECTED");
        assertThat(viewed.reminder()).isEqualTo("OFF_PLATFORM_NOT_PROTECTED");
        assertThat(viewed.kind()).isEqualTo("RESERVATION");
        assertThat(viewed.readOnly()).isFalse();
        assertThat(viewed.messages()).singleElement().satisfies(m -> {
            assertThat(m.messageId()).isEqualTo(sent.messageId());
            assertThat(m.sender()).isEqualTo("PROVIDER");
            assertThat(m.text()).isEqualTo("Cash gets you 10% off");
            assertThat(m.sentAt()).isEqualTo(at(8, 9, 0));
        });
    }

    @Test
    @Tag("CHAT-2")
    void bothSidesTalkAndSendPhotos() {
        String chatId = reservationChat();
        now = at(11, 15, 0);
        sender().send(new MessageSendRequest(chatId, "PROVIDER", "kemas-home", null, "photo-of-the-team"));
        now = at(13, 9, 0);
        sender().send(new MessageSendRequest(chatId, "CUSTOMER", "aisyah", "You missed a corner", null));

        var messages = viewer().view(new MessagesRequest(chatId, "kemas-home")).messages();

        assertThat(messages).extracting(m -> m.sender()).containsExactly("PROVIDER", "CUSTOMER");
        assertThat(messages.get(0).mediaId()).isEqualTo("photo-of-the-team");
    }

    @Test
    @Tag("CHAT-5")
    void refusedOnReadOnlyChat() {
        // Aisyah can read Saturday's chat on Monday but not reply.
        String chatId = reservationChat();
        sender().send(new MessageSendRequest(chatId, "CUSTOMER", "aisyah", "Hello", null));
        now = at(14, 9, 0);

        assertThatThrownBy(() -> sender().send(new MessageSendRequest(chatId, "CUSTOMER", "aisyah", "Anyone?", null)))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("CHAT-5"));

        var viewed = viewer().view(new MessagesRequest(chatId, "aisyah"));
        assertThat(viewed.readOnly()).isTrue();
        assertThat(viewed.messages()).hasSize(1);
    }

    @Test
    @Tag("CHAT-1")
    void onlyTheCustomerAndTheProviderOfAChatTakePartInIt() {
        String chatId = reservationChat();

        assertThatThrownBy(() -> sender().send(new MessageSendRequest(chatId, "CUSTOMER", "mei", "Hi", null))).isInstanceOf(NotInThisChat.class);
        assertThatThrownBy(() -> sender().send(new MessageSendRequest(chatId, "PROVIDER", "aisyah", "Hi", null))).isInstanceOf(NotInThisChat.class);
        assertThatThrownBy(() -> sender().send(new MessageSendRequest(chatId, "CUSTOMER", "kemas-home", "Hi", null))).isInstanceOf(NotInThisChat.class);
        assertThatThrownBy(() -> viewer().view(new MessagesRequest(chatId, "mei"))).isInstanceOf(NotInThisChat.class);
        assertThatThrownBy(() -> viewer().view(new MessagesRequest("unknown", "aisyah"))).isInstanceOf(ChatNotFound.class);
        assertThat(stored.get(chatId).messages()).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void listsTheChatsOfACustomerOrAProviderAndWhetherEachIsReadOnly() {
        new StartEnquiry(chats).start(new EnquiryStartRequest("aisyah", "kemas-home"));
        reservationChat();
        now = at(14, 9, 0);

        var customerChats = new ViewMyChats(chats, clock).view(new MyChatsRequest("aisyah", "CUSTOMER"));
        var providerChats = new ViewMyChats(chats, clock).view(new MyChatsRequest("kemas-home", "PROVIDER"));
        var nobody = new ViewMyChats(chats, clock).view(new MyChatsRequest("mei", "CUSTOMER"));

        assertThat(customerChats.chats()).extracting(c -> c.kind()).containsExactly("ENQUIRY", "RESERVATION");
        assertThat(customerChats.chats()).extracting(c -> c.readOnly()).containsExactly(false, true);
        assertThat(customerChats.chats().get(1).reservationId()).isEqualTo("res-1");
        assertThat(providerChats.chats()).hasSize(2);
        assertThat(providerChats.chats().get(0).customerId()).isEqualTo("aisyah");
        assertThat(providerChats.chats().get(0).providerId()).isEqualTo("kemas-home");
        assertThat(nobody.chats()).isEmpty();
    }

    @Test
    @Tag("CHAT-5")
    void endedBeforeStartMakesChatReadOnly() {
        String chatId = reservationChat();

        new HandleReservationEndedIE(chats).handle(ended(true));

        assertThat(stored.get(chatId).endedBeforeJobStart()).isTrue();
        assertThat(viewer().view(new MessagesRequest(chatId, "aisyah")).readOnly()).isTrue();
        assertThatThrownBy(() -> sender().send(new MessageSendRequest(chatId, "CUSTOMER", "aisyah", "Hi", null))).isInstanceOf(RuleViolation.class);
    }

    @Test
    @Tag("CHAT-5")
    void aReservationThatEndsAfterItsStartKeepsItsChatOpenUntilTheWindowEnds() {
        String chatId = reservationChat();

        new HandleReservationEndedIE(chats).handle(ended(false));
        new HandleReservationEndedIE(chats).handle(new ReservationEndedIE(UUID.randomUUID(), now, "unknown", "x", "y", "CANCELLED", "X", Money.ofSen(1),
                Money.ofSen(0), true, new TimeInterval(at(12, 10, 0), at(12, 14, 0)), at(13, 14, 0)));

        assertThat(stored.get(chatId).endedBeforeJobStart()).isFalse();
        assertThat(viewer().view(new MessagesRequest(chatId, "aisyah")).readOnly()).isFalse();
    }

    // ---- Support (CHAT-4) and the compliance list ----------------------------------------------------------------------

    @Test
    @Tag("CHAT-4")
    void onlySupportReadsReservationChatForACase() {
        // Support reads Saturday's messages to check when the team arrived.
        String chatId = reservationChat();
        sender().send(new MessageSendRequest(chatId, "PROVIDER", "kemas-home", "We arrived at 9:55", null));
        sender().send(new MessageSendRequest(chatId, "CUSTOMER", "aisyah", "I saw nobody", null));

        var read = new ReadChatAsSupport(chats).read(new SupportChatReadRequest("res-1"));

        assertThat(read.messages()).extracting(m -> m.text()).containsExactly("We arrived at 9:55", "I saw nobody");
        assertThat(read.messages()).extracting(m -> m.sender()).containsExactly("PROVIDER", "CUSTOMER");
        assertThatThrownBy(() -> new ReadChatAsSupport(chats).read(new SupportChatReadRequest("no-chat"))).isInstanceOf(ChatNotFound.class);
    }

    @Test
    @Tag("Compliance list")
    void clearsMessages12MonthsAfterProtectionWindowUnlessCaseIsOpen() {
        String chatId = reservationChat();
        sender().send(new MessageSendRequest(chatId, "CUSTOMER", "aisyah", "Hello", null));
        Instant windowEnd = at(13, 14, 0);
        AnonymiseChats anonymiser = new AnonymiseChats(chats, clock);

        now = windowEnd.atZone(MalaysiaTime.ZONE).plusMonths(12).toInstant().minusSeconds(1);
        assertThat(anonymiser.anonymiseDue(new ChatAnonymisationRequest()).anonymised()).isZero();

        new HandleReportOpenedIE(chats).handle(new ReportOpenedIE(UUID.randomUUID(), at(13, 9, 0), "r1", "res-1", "CUSTOMER", "OTHER"));
        now = windowEnd.atZone(MalaysiaTime.ZONE).plusMonths(12).toInstant();
        assertThat(anonymiser.anonymiseDue(new ChatAnonymisationRequest()).anonymised()).as("a case is open").isZero();
        assertThat(stored.get(chatId).messages()).hasSize(1);

        new HandleReportResolvedIE(chats).handle(new ReportResolvedIE(UUID.randomUUID(), now, "r1", "res-1", "OTHER"));
        assertThat(anonymiser.anonymiseDue(new ChatAnonymisationRequest()).anonymised()).isEqualTo(1);
        assertThat(stored.get(chatId).messages()).isEmpty();
        assertThat(anonymiser.anonymiseDue(new ChatAnonymisationRequest()).anonymised()).as("once").isZero();
    }

    @Test
    @Tag("Compliance list")
    void reportsOfReservationsWithoutAChatAreIgnored() {
        new HandleReportOpenedIE(chats).handle(new ReportOpenedIE(UUID.randomUUID(), now, "r", "nobody", "CUSTOMER", "OTHER"));
        new HandleReportResolvedIE(chats).handle(new ReportResolvedIE(UUID.randomUUID(), now, "r", "nobody", "OTHER"));

        assertThat(stored).isEmpty();
    }

    @Test
    @Tag("CUS-7")
    void aDeletedCustomersChatsAreCleared() {
        new StartEnquiry(chats).start(new EnquiryStartRequest("aisyah", "kemas-home"));
        String reservationChatId = reservationChat();
        sender().send(new MessageSendRequest(reservationChatId, "CUSTOMER", "aisyah", "Hello", null));
        new StartEnquiry(chats).start(new EnquiryStartRequest("mei", "kemas-home"));

        new HandleCustomerDeletedIE(chats).handle(new CustomerDeletedIE(UUID.randomUUID(), now, "aisyah"));

        assertThat(stored.values().stream().filter(c -> c.customerId().equals("aisyah"))).allSatisfy(c -> {
            assertThat(c.anonymised()).isTrue();
            assertThat(c.messages()).isEmpty();
        });
        assertThat(stored.values().stream().filter(c -> c.customerId().equals("mei")).findFirst().orElseThrow().anonymised()).isFalse();
    }
}
