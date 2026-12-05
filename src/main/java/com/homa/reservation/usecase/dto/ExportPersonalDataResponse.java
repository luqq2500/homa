package com.homa.reservation.usecase.dto;

import java.util.Map;

/** What Reservation holds about a customer. */
public record ExportPersonalDataResponse(Map<String, Object> data) {}
