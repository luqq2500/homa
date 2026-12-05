package com.homa.ie.events;

import com.homa.ie.port.SupportIE;
import java.time.Instant;

/** Support lifted a provider's suspension: it can be reserved again (REPORT-10). */
public record ProviderSuspensionLiftedIE(String eventId, Instant occurredAt, String providerId) implements SupportIE {}
