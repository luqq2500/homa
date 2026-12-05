package com.homa.payment.usecase.dto;

import java.util.Map;

/** What Payment holds about a customer. */
public record ExportPersonalDataResponse(Map<String, Object> data) {}
