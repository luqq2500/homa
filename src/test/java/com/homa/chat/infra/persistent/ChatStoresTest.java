package com.homa.chat.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.domain.ChatKind;
import com.homa.chat.domain.CustomerId;
import com.homa.chat.domain.Message;
import com.homa.chat.domain.Party;
import com.homa.chat.domain.ProviderId;
import com.homa.chat.usecase.port.out.ProviderDirectory;
import com.homa.shared.persistence.ConcurrentChange;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Instant;
import java.util.Optional;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Chats, and who Chat knows, in a real Postgres. */
class ChatStoresTest {

    private static final CustomerId AISYAH = new CustomerId("aisyah-1");
    private static final CustomerId MEI = new CustomerId("mei-1");
    private static final ProviderId KEMAS_HOME = new ProviderId("kemas-home");
    private static final ProviderId ZAINAB_HOME = new ProviderId("zainab-home");
    private static final Instant MONDAY_20_00 = Instant.parse("2026-12-07T12:00:00Z");
    private static final Instant FRIDAY_18_00 = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant SUNDAY_14_00 = Instant.parse("2026-12-13T06:00:00Z");

    private JdbcClient jdbc;
    private JdbcChats chats;
    private JdbcCustomerDirectory customers;
    private JdbcProviderDirectory providers;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        jdbc = JdbcClient.create(dataSource);
        chats = new JdbcChats(jdbc);
        customers = new JdbcCustomerDirectory(jdbc);
        providers = new JdbcProviderDirectory(jdbc);
    }

    private static Chat saturdaysChat() {
        return Chat.forReservation("reservation-1", AISYAH, KEMAS_HOME, SUNDAY_14_00);
    }

    // Chats

    @Test
    @Tag("CHAT-2")
    void everyRepositoryRoundTripsItsAggregate() {
        chats.save(saturdaysChat());

        Chat found = chats.find(new ChatId("reservation-1")).orElseThrow();

        assertThat(found.kind()).isEqualTo(ChatKind.RESERVATION);
        assertThat(found.customer()).isEqualTo(AISYAH);
        assertThat(found.provider()).isEqualTo(KEMAS_HOME);
        assertThat(found.reservationId()).contains("reservation-1");
        assertThat(found.readOnlyFrom()).contains(SUNDAY_14_00);
        assertThat(found.messages()).isEmpty();
        assertThat(found.version()).isEqualTo(1);
    }

    @Test
    @Tag("CHAT-1")
    void anEnquiryIsStoredWithoutAReservationOrAnEnd() {
        Chat enquiry = Chat.enquiry(AISYAH, KEMAS_HOME);
        chats.save(enquiry);

        Chat found = chats.find(enquiry.id()).orElseThrow();

        assertThat(found.kind()).isEqualTo(ChatKind.ENQUIRY);
        assertThat(found.reservationId()).isEmpty();
        assertThat(found.readOnlyFrom()).isEmpty();
    }

    @Test
    @Tag("CHAT-2")
    void aChatThatWasNeverStoredIsNotFound() {
        assertThat(chats.find(new ChatId("nothing"))).isEmpty();
    }

    @Test
    @Tag("CHAT-2")
    void messagesAreKeptInTheOrderTheyWereSentWithTheirPhotos() {
        chats.save(saturdaysChat());
        Chat chat = chats.find(new ChatId("reservation-1")).orElseThrow();
        chat.post(Party.CUSTOMER, "Hello Azman", Optional.empty(), MONDAY_20_00);
        chat.post(Party.PROVIDER, "", Optional.of("chat/siti-and-nurul.jpg"), FRIDAY_18_00);
        chats.save(chat);

        Chat found = chats.find(new ChatId("reservation-1")).orElseThrow();

        assertThat(found.messages())
                .containsExactly(
                        new Message(Party.CUSTOMER, "Hello Azman", Optional.empty(), MONDAY_20_00),
                        new Message(Party.PROVIDER, "", Optional.of("chat/siti-and-nurul.jpg"), FRIDAY_18_00));
        assertThat(found.version()).isEqualTo(2);
    }

    @Test
    @Tag("CHAT-2")
    void aSecondSaveAddsOnlyTheNewMessages() {
        chats.save(saturdaysChat());
        Chat first = chats.find(new ChatId("reservation-1")).orElseThrow();
        first.post(Party.CUSTOMER, "One", Optional.empty(), MONDAY_20_00);
        chats.save(first);
        Chat second = chats.find(new ChatId("reservation-1")).orElseThrow();
        second.post(Party.PROVIDER, "Two", Optional.empty(), FRIDAY_18_00);
        chats.save(second);

        Chat found = chats.find(new ChatId("reservation-1")).orElseThrow();

        assertThat(found.messages()).extracting(Message::text).containsExactly("One", "Two");
        assertThat(found.version()).isEqualTo(3);
    }

    @Test
    @Tag("CHAT-5")
    void aChatThatWasClosedEarlyKeepsWhenItClosed() {
        chats.save(saturdaysChat());
        Chat chat = chats.find(new ChatId("reservation-1")).orElseThrow();
        chat.reservationEnded(true, FRIDAY_18_00);
        chats.save(chat);

        assertThat(chats.find(new ChatId("reservation-1")).orElseThrow().readOnlyFrom()).contains(FRIDAY_18_00);
    }

    @Test
    @Tag("CHAT-2")
    void whoeverSavesSecondOnTopOfAChatThatChangedLosesAndNothingIsOverwritten() {
        chats.save(saturdaysChat());
        Chat aisyahsView = chats.find(new ChatId("reservation-1")).orElseThrow();
        Chat azmansView = chats.find(new ChatId("reservation-1")).orElseThrow();
        aisyahsView.post(Party.CUSTOMER, "Hello", Optional.empty(), MONDAY_20_00);
        azmansView.post(Party.PROVIDER, "Hi", Optional.empty(), MONDAY_20_00);
        chats.save(aisyahsView);

        assertThatThrownBy(() -> chats.save(azmansView)).isInstanceOf(ConcurrentChange.class);

        assertThat(chats.find(new ChatId("reservation-1")).orElseThrow().messages())
                .extracting(Message::text)
                .containsExactly("Hello");
    }

    @Test
    @Tag("CHAT-1")
    void aCustomerHasOnlyOneEnquiryWithAProviderSoTheSecondOneIsRefused() {
        chats.save(Chat.enquiry(AISYAH, KEMAS_HOME));

        assertThatThrownBy(() -> chats.save(Chat.enquiry(AISYAH, KEMAS_HOME))).isInstanceOf(ConcurrentChange.class);
        assertThat(chats.findOfCustomer(AISYAH)).hasSize(1);
    }

    @Test
    @Tag("CHAT-1")
    void theEnquiryIsFoundByItsCustomerAndProviderAndNotByAnotherPair() {
        Chat enquiry = Chat.enquiry(AISYAH, KEMAS_HOME);
        chats.save(enquiry);
        chats.save(saturdaysChat());

        assertThat(chats.findEnquiry(AISYAH, KEMAS_HOME)).map(Chat::id).contains(enquiry.id());
        assertThat(chats.findEnquiry(MEI, KEMAS_HOME)).isEmpty();
        assertThat(chats.findEnquiry(AISYAH, ZAINAB_HOME)).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void aCustomerMayHaveAnEnquiryWithEachProviderAndOneChatForEachReservation() {
        chats.save(Chat.enquiry(AISYAH, KEMAS_HOME));
        chats.save(Chat.enquiry(AISYAH, ZAINAB_HOME));
        chats.save(saturdaysChat());
        chats.save(Chat.forReservation("reservation-2", AISYAH, KEMAS_HOME, SUNDAY_14_00));

        assertThat(chats.findOfCustomer(AISYAH)).hasSize(4);
    }

    @Test
    @Tag("CHAT-1")
    void chatsAreFoundByTheirCustomerAndByTheirProviderWithTheirMessages() {
        chats.save(saturdaysChat());
        Chat mine = chats.find(new ChatId("reservation-1")).orElseThrow();
        mine.post(Party.CUSTOMER, "Hello", Optional.empty(), MONDAY_20_00);
        chats.save(mine);
        chats.save(Chat.enquiry(MEI, KEMAS_HOME));
        chats.save(Chat.enquiry(MEI, ZAINAB_HOME));

        assertThat(chats.findOfCustomer(AISYAH)).hasSize(1);
        assertThat(chats.findOfCustomer(AISYAH).get(0).messages()).hasSize(1);
        assertThat(chats.findOfCustomer(MEI)).hasSize(2);
        assertThat(chats.findOfProvider(KEMAS_HOME)).hasSize(2);
        assertThat(chats.findOfProvider(ZAINAB_HOME)).hasSize(1);
        assertThat(chats.findOfProvider(new ProviderId("nobody"))).isEmpty();
    }

    // Who Chat knows

    @Test
    @Tag("CHAT-1")
    void aCustomerIsFoundByTheAccountTheySignInWith() {
        customers.save(AISYAH, "GOOGLE:google-aisyah");

        assertThat(customers.findByAccount("GOOGLE:google-aisyah")).contains(AISYAH);
        assertThat(customers.findByAccount("GOOGLE:google-mei")).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void aCustomerToldAgainKeepsOneRowWithTheLatestAccount() {
        customers.save(AISYAH, "GOOGLE:google-aisyah");
        customers.save(AISYAH, "APPLE:apple-aisyah");

        assertThat(customers.findByAccount("APPLE:apple-aisyah")).contains(AISYAH);
        assertThat(customers.findByAccount("GOOGLE:google-aisyah")).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void aProviderIsFoundByIdAndByAccountWithWhetherItCanBeReserved() {
        ProviderDirectory.Entry kemasHome =
                new ProviderDirectory.Entry(KEMAS_HOME, "GOOGLE:google-azman", true, MONDAY_20_00);
        providers.save(kemasHome);

        assertThat(providers.find(KEMAS_HOME)).contains(kemasHome);
        assertThat(providers.findByAccount("GOOGLE:google-azman")).contains(kemasHome);
        assertThat(providers.find(ZAINAB_HOME)).isEmpty();
        assertThat(providers.findByAccount("GOOGLE:google-nobody")).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void aProviderToldAgainReplacesWhatWasKnown() {
        providers.save(new ProviderDirectory.Entry(KEMAS_HOME, "GOOGLE:google-azman", true, MONDAY_20_00));
        ProviderDirectory.Entry later = new ProviderDirectory.Entry(KEMAS_HOME, "GOOGLE:google-azman", false, FRIDAY_18_00);
        providers.save(later);

        assertThat(providers.find(KEMAS_HOME)).contains(later);
    }

    @Test
    void aClearedChatLosesItsStoredMessagesAndIsNotFoundAgainAsHoldingAny() {
        Chat chat = saturdaysChat();
        chat.post(com.homa.chat.domain.Party.CUSTOMER, "The gate code is 1234", java.util.Optional.of("photos/gate"), FRIDAY_18_00);
        chats.save(chat);
        Chat stored = chats.find(chat.id()).orElseThrow();
        assertThat(chats.findReservationChatsReadOnlyBy(SUNDAY_14_00)).hasSize(1);
        assertThat(chats.findReservationChatsReadOnlyBy(SUNDAY_14_00.minusSeconds(1))).isEmpty();

        stored.anonymise(SUNDAY_14_00.plusSeconds(86_400L * 366), false);
        chats.save(stored);

        assertThat(chats.find(chat.id()).orElseThrow().messages()).isEmpty();
        assertThat(chats.findReservationChatsReadOnlyBy(SUNDAY_14_00.plusSeconds(86_400L * 366))).isEmpty();
    }

    @Test
    void aForgottenCustomerIsNoLongerFoundByAccount() {
        customers.save(AISYAH, "GOOGLE:google-aisyah");

        customers.forget(AISYAH);

        assertThat(customers.findByAccount("GOOGLE:google-aisyah")).isEmpty();
    }

    @Test
    void anOpenReportIsRememberedUntilItIsResolved() {
        com.homa.chat.infra.persistent.JdbcOpenReports openReports = new com.homa.chat.infra.persistent.JdbcOpenReports(jdbc);

        openReports.opened("report-1", "reservation-1");
        openReports.opened("report-1", "reservation-1");
        assertThat(openReports.anyOpenAbout("reservation-1")).isTrue();

        openReports.resolved("report-1");
        assertThat(openReports.anyOpenAbout("reservation-1")).isFalse();
    }
}
