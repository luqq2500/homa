package com.homa.chat.usecase.dto;

/** {@code account} is the Google or Apple account that signed in, such as GOOGLE:1234. */
public record StartEnquiryRequest(String account, String providerId) {}
