package com.homa.chat.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** A reservation chat keeps its messages until twelve months after it stopped taking them. */
class ChatRetentionTest {

    private static final Instant WINDOW_END = Instant.parse("2026-12-13T06:00:00Z");
    private static final Instant TWELVE_MONTHS_LATER = Instant.parse("2027-12-13T06:00:00Z");
    private static final Instant DURING_THE_JOB = Instant.parse("2026-12-12T03:00:00Z");

    private static Chat reservationChatWithAMessage() {
        Chat chat = Chat.forReservation("reservation-1", new CustomerId("customer-1"), new ProviderId("provider-1"), WINDOW_END);
        chat.post(Party.CUSTOMER, "The gate code is 1234", Optional.of("photos/gate"), DURING_THE_JOB);
        return chat;
    }

    @Test
    void reservationChatMessagesAndPhotosAreClearedTwelveMonthsAfterTheWindowEnds() {
        Chat chat = reservationChatWithAMessage();

        assertThat(chat.anonymise(TWELVE_MONTHS_LATER, false)).isTrue();

        assertThat(chat.messages()).isEmpty();
        assertThat(chat.id().value()).isEqualTo("reservation-1");
    }

    @Test
    void aChatListsEveryPhotoItsMessagesHold() {
        Chat chat = reservationChatWithAMessage();
        chat.post(Party.PROVIDER, "On our way", Optional.empty(), DURING_THE_JOB);
        chat.post(Party.PROVIDER, "", Optional.of("photos/helpers"), DURING_THE_JOB);

        assertThat(chat.photos()).containsExactly("photos/gate", "photos/helpers");
    }

    @Test
    void aChatThatWasClearedHoldsNoPhotos() {
        Chat chat = reservationChatWithAMessage();
        chat.anonymise(TWELVE_MONTHS_LATER, false);

        assertThat(chat.photos()).isEmpty();
    }

    @Test
    void nothingIsClearedBeforeTwelveMonthsAfterTheWindowEnds() {
        Chat chat = reservationChatWithAMessage();

        assertThat(chat.anonymise(TWELVE_MONTHS_LATER.minusSeconds(1), false)).isFalse();
        assertThat(chat.messages()).hasSize(1);
    }

    @Test
    void aChatOfAReservationInAnOpenReportIsKept() {
        Chat chat = reservationChatWithAMessage();

        assertThat(chat.anonymise(TWELVE_MONTHS_LATER.plusSeconds(1), true)).isFalse();
        assertThat(chat.messages()).hasSize(1);
    }

    @Test
    void anEnquiryIsNeverClearedByTheReservationRetention() {
        Chat enquiry = Chat.enquiry(new CustomerId("customer-1"), new ProviderId("provider-1"));
        enquiry.post(Party.CUSTOMER, "Do you clean ovens?", Optional.empty(), DURING_THE_JOB);

        assertThat(enquiry.anonymise(TWELVE_MONTHS_LATER.plusSeconds(86_400L * 3650), false)).isFalse();
        assertThat(enquiry.messages()).hasSize(1);
    }

    @Test
    void anEmptyChatHasNothingToClear() {
        Chat chat = Chat.forReservation("reservation-1", new CustomerId("customer-1"), new ProviderId("provider-1"), WINDOW_END);

        assertThat(chat.anonymise(TWELVE_MONTHS_LATER, false)).isFalse();
    }

    @Test
    void aDeletedCustomersEnquiryIsClearedAtOnce() {
        Chat enquiry = Chat.enquiry(new CustomerId("customer-1"), new ProviderId("provider-1"));
        enquiry.post(Party.CUSTOMER, "Do you clean ovens?", Optional.empty(), DURING_THE_JOB);

        assertThat(enquiry.anonymiseForDeletedCustomer(DURING_THE_JOB)).isTrue();

        assertThat(enquiry.messages()).isEmpty();
        assertThat(enquiry.anonymiseForDeletedCustomer(DURING_THE_JOB)).isFalse();
    }

    @Test
    void aDeletedCustomersChatOfAFinishedReservationIsCleared() {
        Chat chat = reservationChatWithAMessage();

        assertThat(chat.anonymiseForDeletedCustomer(WINDOW_END)).isTrue();
        assertThat(chat.messages()).isEmpty();
    }

    @Test
    void aDeletedCustomersChatThatStillTakesMessagesKeepsThem() {
        Chat chat = reservationChatWithAMessage();

        assertThat(chat.anonymiseForDeletedCustomer(DURING_THE_JOB)).isFalse();
        assertThat(chat.messages()).hasSize(1);
    }
}
