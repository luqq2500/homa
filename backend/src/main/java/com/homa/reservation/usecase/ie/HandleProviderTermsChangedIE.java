package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.AcceptancePolicy;
import com.homa.reservation.domain.DailyHours;
import com.homa.reservation.domain.ProviderCapacity;
import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.usecase.port.in.ProviderTermsChangedIEHandler;
import com.homa.reservation.usecase.port.out.ProviderCapacityRepository;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.Map;

/** The holds already made are untouched when the terms change: a deactivated helper's jobs stay as they are (PRV-16). */
public final class HandleProviderTermsChangedIE implements ProviderTermsChangedIEHandler {

    private final ProviderCapacityRepository capacities;

    public HandleProviderTermsChangedIE(ProviderCapacityRepository capacities) {
        this.capacities = capacities;
    }

    @Override
    public void handle(ProviderTermsChangedIE event) {
        Map<DayOfWeek, DailyHours> hours = new EnumMap<>(DayOfWeek.class);
        for (ProviderTermsChangedIE.WorkingDay day : event.workingHours()) {
            hours.put(DayOfWeek.valueOf(day.dayOfWeek()), new DailyHours(LocalTime.parse(day.start()), LocalTime.parse(day.end())));
        }
        ProviderTerms terms = new ProviderTerms(
                event.providerId(),
                event.reservable(),
                event.jobs(),
                event.tools(),
                event.cities(),
                Money.ofSen(event.hourlyRate().sen()),
                Money.ofSen(event.travelFee().sen()),
                AcceptancePolicy.valueOf(event.acceptancePolicy()),
                Duration.ofMinutes(event.minimumNoticeMinutes()),
                event.minimumHelpers(),
                Duration.ofMinutes(event.minimumDurationMinutes()),
                hours,
                Duration.ofMinutes(event.bufferMinutes()),
                event.activeHelpers());
        ProviderCapacity capacity = capacities.find(event.providerId()).map(c -> c.withTerms(terms)).orElseGet(() -> ProviderCapacity.of(terms));
        capacities.save(capacity);
    }
}
