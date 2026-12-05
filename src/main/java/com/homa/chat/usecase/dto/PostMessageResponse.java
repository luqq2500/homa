package com.homa.chat.usecase.dto;

import java.time.Instant;

/** The message as it was sent. {@code author} is CUSTOMER or PROVIDER; {@code photo} is null without one. */
public record PostMessageResponse(
        String chatId, String author, String text, String photo, Instant sentAt, String reminder) {}
