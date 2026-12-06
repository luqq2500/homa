package com.homa.chat.domain;

import com.homa.chat.domain.exception.RuleViolation;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A conversation between a customer and a provider. Only a customer starts one: as an Enquiry, which stays open, or from a
 * reservation, which has its own chat (CHAT-1). A reservation's chat is open from Requested until the Protection Window
 * ends (CHAT-2), and read-only after, or at once when the reservation ends before its job start (CHAT-5). Support can read
 * it as evidence (CHAT-4).
 */
public record Chat(
        String id,
        Kind kind,
        String customerId,
        String providerId,
        String reservationId,
        Instant protectionWindowEnd,
        boolean endedBeforeJobStart,
        List<Message> messages,
        int openReports,
        boolean anonymised) {

    /** Every chat shows that payments and arrangements outside Homa aren't protected (CHAT-3). The app words it in each language. */
    public static final String OFF_PLATFORM_REMINDER = "OFF_PLATFORM_NOT_PROTECTED";

    public enum Kind {
        ENQUIRY,
        RESERVATION
    }

    public enum Sender {
        CUSTOMER,
        PROVIDER
    }

    public record Message(String id, Sender sender, String text, String mediaId, Instant sentAt) {}

    public Chat {
        messages = List.copyOf(messages);
    }

    /** A customer asks a provider something before reserving. It stays open (CHAT-1). */
    public static Chat startEnquiry(String id, String customerId, String providerId) {
        requireCustomer(customerId);
        return new Chat(id, Kind.ENQUIRY, customerId, providerId, null, null, false, List.of(), 0, false);
    }

    /** Each reservation starts its own chat when it is Requested; it is open until the Protection Window ends (CHAT-1, CHAT-2). */
    public static Chat openForReservation(String id, String reservationId, String customerId, String providerId, Instant protectionWindowEnd) {
        requireCustomer(customerId);
        return new Chat(id, Kind.RESERVATION, customerId, providerId, reservationId, protectionWindowEnd, false, List.of(), 0, false);
    }

    private static void requireCustomer(String customerId) {
        if (customerId == null || customerId.isBlank()) {
            throw new RuleViolation("CHAT-1", "Only a customer can start a chat");
        }
    }

    /** An Enquiry is always open; a reservation's chat is open until the Protection Window ends, which it has by then (CHAT-2, CHAT-5). */
    public boolean isOpen(Instant now) {
        if (kind == Kind.ENQUIRY) {
            return true;
        }
        return !endedBeforeJobStart && now.isBefore(protectionWindowEnd);
    }

    /** The reservation ended before its job start: its chat is read-only at once (CHAT-5). */
    public Chat reservationEndedBeforeJobStart() {
        return new Chat(id, kind, customerId, providerId, reservationId, protectionWindowEnd, true, messages, openReports, anonymised);
    }

    public Chat send(String messageId, Sender sender, String text, String mediaId, Instant now) {
        if (!isOpen(now)) {
            throw new RuleViolation("CHAT-5", "This chat is read-only");
        }
        if ((text == null || text.isBlank()) && mediaId == null) {
            throw new IllegalArgumentException("A message has a text or a photo");
        }
        List<Message> next = new ArrayList<>(messages);
        next.add(new Message(messageId, sender, text, mediaId, now));
        return new Chat(id, kind, customerId, providerId, reservationId, protectionWindowEnd, endedBeforeJobStart, next, openReports, anonymised);
    }

    public Chat reportOpened() {
        return new Chat(id, kind, customerId, providerId, reservationId, protectionWindowEnd, endedBeforeJobStart, messages, openReports + 1, anonymised);
    }

    public Chat reportResolved() {
        return new Chat(id, kind, customerId, providerId, reservationId, protectionWindowEnd, endedBeforeJobStart, messages, Math.max(0, openReports - 1), anonymised);
    }

    /** Clears what was said and the photos, keeping that a chat happened (Compliance list). */
    public Chat anonymise() {
        return new Chat(id, kind, customerId, providerId, reservationId, protectionWindowEnd, endedBeforeJobStart, List.of(), openReports, true);
    }
}
