package com.homa.customer.usecase.dto;

public record CustomerRegistrationRequest(String subject, String name, String photoReference, String phone, String address, String city, String arrivalNote, String termsVersion) {}
