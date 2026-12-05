package com.homa.provider.usecase.dto;

import java.util.List;

/** The days and hours the provider works, in Malaysian time. A day is "MONDAY", and hours are "08:00" to "18:00". */
public record SetWorkingHoursRequest(String signInProvider, String signInSubject, List<Day> days) {

    public record Day(String dayOfWeek, String from, String to) {}
}
