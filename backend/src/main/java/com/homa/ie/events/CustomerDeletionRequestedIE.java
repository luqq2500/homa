package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A customer asked to delete their account: every reservation that hasn't ended is withdrawn or cancelled first, under CNL-2 and CNL-4 to CNL-6 (CUS-7). */
public record CustomerDeletionRequestedIE(UUID eventId, Instant occurredAt, String customerId) implements IntegrationEvent {}
