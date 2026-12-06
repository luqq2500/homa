package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A provider's terms, as Reservation needs them for search and checkout (SRCH-1 to SRCH-4, RES-1 to RES-6, CAL-3,
 * PRV-16): what it offers, what it costs, when it works, how many helpers are active, and whether it can be reserved
 * (PRV-8, RPT-12).
 */
public record ProviderTermsChangedIE(
        UUID eventId,
        Instant occurredAt,
        String providerId,
        boolean reservable,
        Set<String> jobs,
        Set<String> tools,
        Set<String> cities,
        Money hourlyRate,
        Money travelFee,
        String acceptancePolicy,
        long minimumNoticeMinutes,
        int minimumHelpers,
        long minimumDurationMinutes,
        List<WorkingDay> workingHours,
        long bufferMinutes,
        int activeHelpers)
        implements IntegrationEvent {

    /** The hours worked on one day, in Malaysian time: a day of the week such as MONDAY, and times such as 08:00. */
    public record WorkingDay(String dayOfWeek, String start, String end) {}
}
