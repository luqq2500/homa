package com.homa.provider.usecase.dto;

public record CalendarSettingRequest(String providerId, java.util.List<CalendarSettingRequest.WorkingDay> workingHours, Long bufferMinutes, String externalCalendarKind, String externalCalendarReference) {

    /** One working day, in Malaysian time: a day of the week such as MONDAY, and times such as 08:00. */
    public record WorkingDay(String dayOfWeek, String start, String end) {}
}
