package com.homa.provider.usecase;

import com.homa.provider.domain.Calendar;
import com.homa.provider.domain.DailyHours;
import com.homa.provider.domain.ExternalCalendar;
import com.homa.provider.usecase.dto.CalendarSettingRequest;
import com.homa.provider.usecase.dto.CalendarSettingResponse;
import com.homa.provider.usecase.port.in.CalendarSetter;
import com.homa.provider.usecase.port.out.CalendarRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.Map;

public final class SetCalendar implements CalendarSetter {

    private final ProviderRepository providers;
    private final CalendarRepository calendars;
    private final ProviderTermsPublisher terms;

    public SetCalendar(ProviderRepository providers, CalendarRepository calendars, ProviderTermsPublisher terms) {
        this.providers = providers;
        this.calendars = calendars;
        this.terms = terms;
    }

    @Override
    public CalendarSettingResponse set(CalendarSettingRequest request) {
        Providers.load(providers, request.providerId());
        Calendar calendar = calendars.of(request.providerId());
        if (request.workingHours() != null) {
            Map<DayOfWeek, DailyHours> hours = new EnumMap<>(DayOfWeek.class);
            for (CalendarSettingRequest.WorkingDay day : request.workingHours()) {
                hours.put(DayOfWeek.valueOf(day.dayOfWeek()), new DailyHours(LocalTime.parse(day.start()), LocalTime.parse(day.end())));
            }
            calendar = calendar.withWorkingHours(hours);
        }
        if (request.bufferMinutes() != null) {
            calendar = calendar.withBuffer(Duration.ofMinutes(request.bufferMinutes()));
        }
        if (request.externalCalendarKind() != null) {
            calendar = calendar.syncingWith(
                    new ExternalCalendar(ExternalCalendar.Kind.valueOf(request.externalCalendarKind()), request.externalCalendarReference()));
        }
        calendars.save(request.providerId(), calendar);
        terms.publish(request.providerId());
        return new CalendarSettingResponse(calendar.buffer().toMinutes());
    }
}
