package com.homa.provider.usecase.dto;

/** The provider authorised access to an external calendar and gives the code the calendar service returned. */
public record ConnectCalendarRequest(String signInProvider, String signInSubject, String authorizationCode) {}
