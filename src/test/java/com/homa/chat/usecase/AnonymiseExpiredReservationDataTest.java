package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.chat.domain.Chat;
import com.homa.chat.domain.ChatId;
import com.homa.chat.usecase.dto.PostMessageRequest;
import com.homa.chat.usecase.dto.StartEnquiryRequest;
import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Retention: a reservation chat's messages go twelve months after it stopped taking them, or when the customer is deleted. */
class AnonymiseExpiredReservationDataTest {

    /** The reservation chat stops taking messages on Sunday 13 December 2026 at 14:00 Malaysian time. */
    private static final Instant TWELVE_MONTHS_LATER = Instant.parse("2027-12-13T06:00:00Z");

    private final ChatWorld world = new ChatWorld();

    private Chat reservationChat() {
        return world.chats.find(new ChatId(ChatWorld.RESERVATION)).orElseThrow();
    }

    private String photo;

    private void aMessageIsSentInTheReservationChat() {
        world.theCustomersSaturdayJobIsRequested();
        photo = world.uploadsAPhoto(ChatWorld.AISYAH, ChatWorld.RESERVATION);
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, ChatWorld.RESERVATION, "The gate code is 1234", photo));
    }

    private String anEnquiryWithAMessage() {
        String enquiry = world.startEnquiry.start(new StartEnquiryRequest(ChatWorld.AISYAH, ChatWorld.KEMAS_HOME)).chatId();
        photo = world.uploadsAPhoto(ChatWorld.AISYAH, enquiry);
        world.post.post(new PostMessageRequest(ChatWorld.AISYAH, enquiry, "Do you bring a ladder?", photo));
        return enquiry;
    }

    private void theCustomerIsDeleted() {
        world.customerDataErased.handle(new CustomerDataErasedIE(UUID.randomUUID().toString(), world.clock.instant(), "aisyah-1"));
    }

    @Test
    void theScheduledJobClearsAReservationChatTwelveMonthsAfterItStoppedTakingMessages() {
        aMessageIsSentInTheReservationChat();
        world.clockMovesTo(TWELVE_MONTHS_LATER);

        assertThat(world.anonymise.anonymise()).isEqualTo(1);

        assertThat(reservationChat().messages()).isEmpty();
        assertThat(world.media.has(photo)).isFalse();
    }

    @Test
    void theScheduledJobClearsNothingBeforeTheTwelveMonthsAreOver() {
        aMessageIsSentInTheReservationChat();
        world.clockMovesTo(TWELVE_MONTHS_LATER.minusSeconds(1));

        assertThat(world.anonymise.anonymise()).isZero();
        assertThat(reservationChat().messages()).hasSize(1);
        assertThat(world.media.has(photo)).isTrue();
    }

    @Test
    void theScheduledJobSkipsTheChatOfAReservationInAnOpenReportUntilItIsResolved() {
        aMessageIsSentInTheReservationChat();
        world.reportOpened.handle(
                new ReportOpenedIE(UUID.randomUUID().toString(), world.clock.instant(), "report-1", ChatWorld.RESERVATION));
        world.clockMovesTo(TWELVE_MONTHS_LATER);

        assertThat(world.anonymise.anonymise()).isZero();
        assertThat(reservationChat().messages()).hasSize(1);
        assertThat(world.media.has(photo)).isTrue();

        world.reportResolved.handle(
                new ReportResolvedIE(UUID.randomUUID().toString(), world.clock.instant(), "report-1", ChatWorld.RESERVATION));

        assertThat(world.anonymise.anonymise()).isEqualTo(1);
        assertThat(reservationChat().messages()).isEmpty();
    }

    @Test
    void theScheduledJobLeavesEnquiriesAlone() {
        String enquiry = anEnquiryWithAMessage();
        world.clockMovesTo(TWELVE_MONTHS_LATER.plusSeconds(86_400L * 365));

        assertThat(world.anonymise.anonymise()).isZero();
        assertThat(world.chats.find(new ChatId(enquiry)).orElseThrow().messages()).hasSize(1);
        assertThat(world.media.has(photo)).isTrue();
    }

    @Test
    void aDeletedCustomersEnquiryIsClearedAndTheirAccountIsForgotten() {
        String enquiry = anEnquiryWithAMessage();

        theCustomerIsDeleted();

        assertThat(world.chats.find(new ChatId(enquiry)).orElseThrow().messages()).isEmpty();
        assertThat(world.media.has(photo)).isFalse();
        assertThat(world.customers.findByAccount(ChatWorld.AISYAH)).isEmpty();
        assertThat(world.customers.findByAccount(ChatWorld.MEI)).isPresent();
    }

    @Test
    void aDeletedCustomersOpenReservationChatKeepsItsMessages() {
        aMessageIsSentInTheReservationChat();

        theCustomerIsDeleted();

        assertThat(reservationChat().messages()).hasSize(1);
        assertThat(world.media.has(photo)).isTrue();
    }

    @Test
    void aDeletedCustomersFinishedReservationChatIsCleared() {
        aMessageIsSentInTheReservationChat();
        world.clockMovesTo(ChatWorld.SUNDAY_14_00);

        theCustomerIsDeleted();

        assertThat(reservationChat().messages()).isEmpty();
        assertThat(world.media.has(photo)).isFalse();
    }
}
