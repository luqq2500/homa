package com.homa.ie.events;

import com.homa.ie.port.ProviderIE;
import java.time.Instant;

/** A provider's payout account changed. Payouts wait until the account is verified (SETUP-7). */
public record PayoutAccountChangedIE(
        String eventId, Instant occurredAt, String providerId, String accountReference, boolean verified)
        implements ProviderIE {}
