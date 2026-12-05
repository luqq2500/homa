package com.homa.ie.events;

import com.homa.ie.port.CustomerIE;
import java.time.Instant;

/**
 * A customer registered or changed the profile a reservation is made with: the home address, its city and the arrival
 * note (RES-1). It carries the customer's whole profile, so a consumer keeps the latest event only. {@code account}
 * names the customer's Google or Apple account, such as {@code GOOGLE:1234}.
 */
public record CustomerProfileChangedIE(
        String eventId,
        Instant occurredAt,
        String customerId,
        String account,
        String address,
        String city,
        String arrivalNote)
        implements CustomerIE {}
