package com.homa.feedback.usecase.dto;

import java.util.Map;

/** What Feedback holds about a customer. */
public record ExportPersonalDataResponse(Map<String, Object> data) {}
