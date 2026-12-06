package com.homa.chat.domain;

import com.homa.chat.domain.exception.ChatRuleViolation;
import java.time.Instant;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A conversation between one customer and one provider. Only a customer starts one: as an Enquiry, which stays open, or
 * for a reservation, which has its own chat (CHAT-1). A reservation's chat is open from Requested until its Protection
 * Window ends, and stops at once if the reservation ends before its job start (CHAT-2, CHAT-5). Every chat shows that
 * payments and arrangements outside Homa are not protected (CHAT-3).
 */
public final class Chat {

    /** What every chat reminds both sides of (CHAT-3). */
    public static final String OFF_PLATFORM_REMINDER =
            "Payments and arrangements made outside Homa are not protected by Homa.";

    /** How long after a reservation chat stopped taking messages (its Protection Window ended) it keeps them. */
    private static final Period RETENTION = Period.ofMonths(12);

    private static final java.time.ZoneId MALAYSIA = java.time.ZoneId.of("Asia/Kuala_Lumpur");

    private final ChatId id;
    private final ChatKind kind;
    private final CustomerId customer;
    private final ProviderId provider;
    private final String reservationId;
    private final List<Message> messages;
    private final long version;
    private Instant readOnlyFrom;

    private Chat(
            ChatId id,
            ChatKind kind,
            CustomerId customer,
            ProviderId provider,
            String reservationId,
            Instant readOnlyFrom,
            List<Message> messages,
            long version) {
        this.id = id;
        this.kind = kind;
        this.customer = customer;
        this.provider = provider;
        this.reservationId = reservationId;
        this.readOnlyFrom = readOnlyFrom;
        this.messages = new ArrayList<>(messages);
        this.version = version;
    }

    /** A customer asks a provider something before reserving. It is never closed (CHAT-1). */
    public static Chat enquiry(CustomerId customer, ProviderId provider) {
        return new Chat(ChatId.generate(), ChatKind.ENQUIRY, customer, provider, null, null, List.of(), 0);
    }

    /** A reservation's own chat, opened when it is Requested and open until its Protection Window ends (CHAT-1, CHAT-2). */
    public static Chat forReservation(
            String reservationId, CustomerId customer, ProviderId provider, Instant protectionWindowEnd) {
        ChatId id = new ChatId(reservationId);
        if (protectionWindowEnd == null) {
            throw new IllegalArgumentException("A reservation chat needs when its window ends");
        }
        return new Chat(
                id,
                ChatKind.RESERVATION,
                customer,
                provider,
                reservationId,
                protectionWindowEnd,
                List.of(),
                0);
    }

    public static Chat restore(
            ChatId id,
            ChatKind kind,
            CustomerId customer,
            ProviderId provider,
            String reservationId,
            Instant readOnlyFrom,
            List<Message> messages,
            long version) {
        return new Chat(id, kind, customer, provider, reservationId, readOnlyFrom, messages, version);
    }

    /** One side says something. Nothing can be said once the chat is read-only (CHAT-5). */
    public Message post(Party author, String text, Optional<String> photo, Instant now) {
        if (!isOpen(now)) {
            throw new ChatRuleViolation("This chat is read-only, so no new messages can be sent");
        }
        Message message = new Message(author, text, photo, now);
        messages.add(message);
        return message;
    }

    /** The reservation ended without being completed. Before its job start, its chat stops at once (CHAT-5). */
    public void reservationEnded(boolean beforeJobStart, Instant now) {
        if (kind != ChatKind.RESERVATION) {
            throw new ChatRuleViolation("Only a reservation chat follows its reservation");
        }
        if (beforeJobStart && isOpen(now)) {
            readOnlyFrom = now;
        }
    }

    /**
     * Twelve months after a reservation's chat stopped taking messages, its messages and photos are cleared, unless the
     * reservation is in an open report. An Enquiry is not tied to a reservation, so it is never cleared this way. True
     * when something was cleared now (Compliance: retention).
     */
    public boolean anonymise(Instant now, boolean reservationInAnOpenReport) {
        if (reservationInAnOpenReport || messages.isEmpty() || !retentionIsOver(now)) {
            return false;
        }
        messages.clear();
        return true;
    }

    /** Only a reservation chat has a time it stopped taking messages, so an Enquiry's retention never ends this way. */
    private boolean retentionIsOver(Instant now) {
        return readOnlyFrom != null && !now.isBefore(readOnlyFrom.atZone(MALAYSIA).plus(RETENTION).toInstant());
    }

    /**
     * The customer's account was deleted: what was said in an Enquiry, or in the chat of a reservation that is no longer
     * open, is cleared. A chat that still takes messages keeps them. True when something was cleared.
     */
    public boolean anonymiseForDeletedCustomer(Instant now) {
        if (messages.isEmpty() || (kind == ChatKind.RESERVATION && isOpen(now))) {
            return false;
        }
        messages.clear();
        return true;
    }

    /** Every photo the messages of this chat still hold. */
    public List<String> photos() {
        return messages.stream().flatMap(message -> message.photo().stream()).toList();
    }

    /** An Enquiry is always open; a reservation chat is open until it is read-only (CHAT-2, CHAT-5). */
    public boolean isOpen(Instant now) {
        return readOnlyFrom == null || now.isBefore(readOnlyFrom);
    }

    /** Which side a signed-in person speaks for, if they are in this chat. A customer who is also its provider speaks as the customer. */
    public Optional<Party> partyOf(Optional<CustomerId> asCustomer, Optional<ProviderId> asProvider) {
        if (asCustomer.filter(customer::equals).isPresent()) {
            return Optional.of(Party.CUSTOMER);
        }
        return asProvider.filter(provider::equals).map(found -> Party.PROVIDER);
    }

    public ChatId id() {
        return id;
    }

    public ChatKind kind() {
        return kind;
    }

    public CustomerId customer() {
        return customer;
    }

    public ProviderId provider() {
        return provider;
    }

    /** Set only for a reservation's chat. */
    public Optional<String> reservationId() {
        return Optional.ofNullable(reservationId);
    }

    /** When the chat stops taking messages, once that is known. An Enquiry never does. */
    public Optional<Instant> readOnlyFrom() {
        return Optional.ofNullable(readOnlyFrom);
    }

    public List<Message> messages() {
        return List.copyOf(messages);
    }

    public long version() {
        return version;
    }
}
