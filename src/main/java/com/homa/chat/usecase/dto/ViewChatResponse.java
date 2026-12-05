package com.homa.chat.usecase.dto;

import java.time.Instant;
import java.util.List;

/**
 * A chat as its customer or provider sees it. {@code open} says whether a message can still be sent;
 * {@code readOnlyFrom} says when it stops taking them, and is null for an Enquiry. {@code reservationId} is null for an
 * Enquiry.
 */
public record ViewChatResponse(
        String chatId,
        String kind,
        String reservationId,
        String customerId,
        String providerId,
        boolean open,
        Instant readOnlyFrom,
        List<Line> messages,
        String reminder) {

    /** One message: {@code author} is CUSTOMER or PROVIDER; {@code photo} is null without one. */
    public record Line(String author, String text, String photo, Instant sentAt) {}
}
