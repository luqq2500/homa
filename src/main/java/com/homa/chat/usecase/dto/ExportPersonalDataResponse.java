package com.homa.chat.usecase.dto;

import java.util.Map;

/** What Chat holds about a customer. */
public record ExportPersonalDataResponse(Map<String, Object> data) {}
