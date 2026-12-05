package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.AcceptancePolicy;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderSchedule;
import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.domain.WorkingDay;
import com.homa.reservation.usecase.port.in.ProviderTermsChangedIEHandler;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;

/**
 * Keeps the provider's terms and working hours as the Provider context last announced them (OFFER-1 to OFFER-9). An
 * announcement older than the one in use is ignored, so a late delivery cannot bring old terms back. A checkout or a
 * reservation that already exists keeps the terms it was made with (RES-9).
 */
public final class HandleProviderTermsChangedIE implements ProviderTermsChangedIEHandler {

    private final ProviderTermsRepository terms;
    private final ProviderScheduleRepository schedules;

    public HandleProviderTermsChangedIE(ProviderTermsRepository terms, ProviderScheduleRepository schedules) {
        this.terms = terms;
        this.schedules = schedules;
    }

    @Override
    public void handle(ProviderTermsChangedIE event) {
        ProviderId id = new ProviderId(event.providerId());
        boolean newer = terms.find(id).map(known -> !known.asOf().isAfter(event.occurredAt())).orElse(true);
        if (!newer) {
            return;
        }
        terms.save(new ProviderTerms(
                id,
                event.providerAccount(),
                event.reservable(),
                event.jobs(),
                event.cities(),
                event.hourlyRate(),
                event.travelFee(),
                AcceptancePolicy.valueOf(event.acceptancePolicy()),
                Duration.ofMinutes(event.minimumNoticeMinutes()),
                Duration.ofMinutes(event.bufferMinutes()),
                event.minimumHelpers(),
                Duration.ofMinutes(event.minimumDurationMinutes()),
                event.activeHelperCount(),
                event.occurredAt()));
        ProviderSchedule schedule = schedules.load(id);
        schedule.updateWorkingHours(event.occurredAt(), workingDays(event.workingHours()));
        schedules.save(schedule);
    }

    private static List<WorkingDay> workingDays(List<ProviderTermsChangedIE.WorkingDay> days) {
        return days.stream()
                .map(day -> new WorkingDay(
                        DayOfWeek.valueOf(day.dayOfWeek()), LocalTime.parse(day.from()), LocalTime.parse(day.to())))
                .toList();
    }
}
