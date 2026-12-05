package com.homa.shared.outbox;

/** An event as the outbox holds it: its ID, the class it was written from, and its JSON. */
public record OutboxEntry(String eventId, String type, String payload) {}
