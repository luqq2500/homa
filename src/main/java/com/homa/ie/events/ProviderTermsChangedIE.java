package com.homa.ie.events;

import com.homa.ie.port.ProviderIE;
import com.homa.kernel.Money;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * A provider's terms changed: whether it can be reserved, and everything a reservation is priced and checked against
 * (SETUP-2, TEAM-3, OFFER-1 to OFFER-9). It always carries all of them, so a consumer keeps the latest event only.
 * Times are minutes; working hours are in Malaysian time. {@code providerAccount} names the Google or Apple account
 * the provider signs in with, such as {@code GOOGLE:1234}, so a context can tell which provider a signed-in user runs.
 */
public record ProviderTermsChangedIE(
        String eventId,
        Instant occurredAt,
        String providerId,
        String providerAccount,
        boolean reservable,
        Set<String> jobs,
        Set<String> tools,
        Set<String> cities,
        Money hourlyRate,
        Money travelFee,
        String acceptancePolicy,
        long minimumNoticeMinutes,
        long bufferMinutes,
        int minimumHelpers,
        long minimumDurationMinutes,
        List<WorkingDay> workingHours,
        int activeHelperCount)
        implements ProviderIE {

    /** One working day: the day of the week ("MONDAY") and the hours, such as "08:00" to "18:00". */
    public record WorkingDay(String dayOfWeek, String from, String to) {}
}
