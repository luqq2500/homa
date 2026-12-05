package com.homa.chat.usecase.dto;

import java.time.Instant;
import java.util.List;

/** A reservation's whole chat, as it stands, for Support to read. */
public record ReadChatEvidenceResponse(
        String chatId,
        String reservationId,
        String customerId,
        String providerId,
        boolean open,
        List<Line> messages,
        String reminder) {

    /** One message: {@code author} is CUSTOMER or PROVIDER; {@code photo} is null without one. */
    public record Line(String author, String text, String photo, Instant sentAt) {}
}
