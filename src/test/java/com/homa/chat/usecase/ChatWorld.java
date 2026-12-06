package com.homa.chat.usecase;

import com.homa.chat.usecase.ie.HandleCustomerDataErasedIE;
import com.homa.chat.usecase.ie.HandleCustomerProfileChangedIE;
import com.homa.chat.usecase.ie.HandleReportOpenedIE;
import com.homa.chat.usecase.ie.HandleReportResolvedIE;
import com.homa.chat.usecase.ie.HandleProviderTermsChangedIE;
import com.homa.chat.usecase.ie.HandleReservationEndedIE;
import com.homa.chat.usecase.ie.HandleReservationRequestedIE;
import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.kernel.Money;
import com.homa.testsupport.SettableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Everything the Chat usecases are tested against: Kemas Home, Azman's provider; Aisyah and Mei, who are customers;
 * Aisyah's Saturday job, 10:00 to 14:00, whose Protection Window ends on Sunday at 14:00; the clock at Monday 20:00; and
 * every usecase wired to in-memory stores.
 */
final class ChatWorld {

    static final String AZMAN = "GOOGLE:google-azman";
    static final String AISYAH = "GOOGLE:google-aisyah";
    static final String MEI = "GOOGLE:google-mei";
    static final String SITI = "GOOGLE:google-siti";
    static final String KEMAS_HOME = "kemas-home";
    static final String RESERVATION = "reservation-1";
    static final Instant SATURDAY_10_00 = Instant.parse("2026-12-12T02:00:00Z");
    static final Instant SATURDAY_14_00 = Instant.parse("2026-12-12T06:00:00Z");
    static final Instant SUNDAY_14_00 = Instant.parse("2026-12-13T06:00:00Z");

    final SettableClock clock = SettableClock.atStart();
    final InMemoryChats chats = new InMemoryChats();
    final InMemoryCustomerDirectory customers = new InMemoryCustomerDirectory();
    final InMemoryProviderDirectory providers = new InMemoryProviderDirectory();
    final InMemoryOpenReports openReports = new InMemoryOpenReports();
    final InMemoryMediaStore media = new InMemoryMediaStore();

    final CustomerStartEnquiry startEnquiry = new CustomerStartEnquiry(chats, customers, providers, clock);
    final PartyPostMessage post = new PartyPostMessage(chats, customers, providers, media, clock);
    final PartyRequestChatPhotoUpload photoUpload = new PartyRequestChatPhotoUpload(chats, customers, providers, media);
    final PartyViewChat view = new PartyViewChat(chats, customers, providers, media, clock);
    final PartyListChats list = new PartyListChats(chats, customers, providers, clock);
    final SupportReadChat evidence = new SupportReadChat(chats, media, clock);
    final HandleReservationRequestedIE reservationRequested = new HandleReservationRequestedIE(chats);
    final HandleReservationEndedIE reservationEnded = new HandleReservationEndedIE(chats);
    final HandleCustomerProfileChangedIE customerProfileChanged = new HandleCustomerProfileChangedIE(customers);
    final HandleProviderTermsChangedIE providerTermsChanged = new HandleProviderTermsChangedIE(providers);
    final AnonymiseExpiredReservationData anonymise = new AnonymiseExpiredReservationData(chats, openReports, media, clock);
    final HandleReportOpenedIE reportOpened = new HandleReportOpenedIE(openReports);
    final HandleReportResolvedIE reportResolved = new HandleReportResolvedIE(openReports);
    final HandleCustomerDataErasedIE customerDataErased = new HandleCustomerDataErasedIE(chats, customers, media, clock);

    /** Aisyah and Mei are registered customers, and Kemas Home can be reserved and asked questions. */
    ChatWorld() {
        customerRegisters("aisyah-1", AISYAH);
        customerRegisters("mei-1", MEI);
        theProviderAnnounces(true, clock.instant());
    }

    /** A party asks for a place to upload a photo for the chat, and the photo arrives there. Gives the key to quote. */
    String uploadsAPhoto(String account, String chatId) {
        String key = photoUpload
                .requestUpload(new com.homa.chat.usecase.dto.RequestChatPhotoUploadRequest(account, chatId, "image/jpeg", 200_000))
                .key();
        media.uploaded(key);
        return key;
    }

    void customerRegisters(String customerId, String account) {
        customerProfileChanged.handle(new CustomerProfileChangedIE(
                UUID.randomUUID().toString(), clock.instant(), customerId, account, "12 Jalan Salak", "Salak Tinggi", "Guard"));
    }

    void theProviderAnnounces(boolean reservable, Instant at) {
        providerTermsChanged.handle(new ProviderTermsChangedIE(
                UUID.randomUUID().toString(),
                at,
                KEMAS_HOME,
                AZMAN,
                reservable,
                Set.of("kitchen cleaning"),
                Set.of(),
                Set.of("Salak Tinggi"),
                Money.ofRinggit(25),
                Money.ofRinggit(20),
                "REQUEST",
                60,
                30,
                1,
                60,
                List.of(),
                2));
    }

    /** Aisyah's Saturday job is Requested, so its chat opens. */
    void theCustomersSaturdayJobIsRequested() {
        reservationRequested.handle(new ReservationRequestedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                RESERVATION,
                "aisyah-1",
                "GOOGLE:google-customer",
                KEMAS_HOME,
                "GOOGLE:google-provider",
                SATURDAY_10_00,
                SATURDAY_14_00,
                SUNDAY_14_00));
    }

    /** The reservation ended at the clock's time, without being completed. */
    void theCustomersSaturdayJobEnds(boolean beforeTheJobStarted) {
        reservationEnded.handle(new ReservationEndedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                RESERVATION,
                "aisyah-1",
                KEMAS_HOME,
                "CANCELLED",
                "CUSTOMER_CANCELLED",
                Money.ofRinggit(220),
                Money.ofSen(0),
                SUNDAY_14_00,
                beforeTheJobStarted));
    }

    void clockMovesTo(Instant instant) {
        clock.advance(Duration.between(clock.instant(), instant));
    }
}
