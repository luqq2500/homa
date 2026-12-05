package com.homa.chat.usecase.dto;

/** The Enquiry, which is the one the customer already had with this provider if there was one. */
public record StartEnquiryResponse(String chatId, String kind, boolean open, String reminder) {}
