package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A customer's account was deleted: their reservations, chats and cases are anonymised; payment records stay (CUS-7, Compliance list). */
public record CustomerDeletedIE(UUID eventId, Instant occurredAt, String customerId) implements IntegrationEvent {}
