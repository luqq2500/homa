package com.homa.customer.usecase.dto;

import java.util.Map;

/** What the Customer context holds about a customer. {@code account} is the Google or Apple account they sign in with. */
public record ExportPersonalDataResponse(String customerId, String account, Map<String, Object> data) {}
