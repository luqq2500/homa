package com.homa.ie.events;

import com.homa.ie.port.HomeownerIE;
import java.time.Instant;

/**
 * A homeowner registered or changed the profile a reservation is made with: the home address, its city and the arrival
 * note (RES-1). It carries the homeowner's whole profile, so a consumer keeps the latest event only. {@code account}
 * names the homeowner's Google or Apple account, such as {@code GOOGLE:1234}.
 */
public record HomeownerProfileChangedIE(
        String eventId,
        Instant occurredAt,
        String homeownerId,
        String account,
        String address,
        String city,
        String arrivalNote)
        implements HomeownerIE {}
