package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A customer asked for their personal data in the app: Support opens a case (CUS-6). */
public record CustomerDataRequestedIE(UUID eventId, Instant occurredAt, String customerId) implements IntegrationEvent {}
