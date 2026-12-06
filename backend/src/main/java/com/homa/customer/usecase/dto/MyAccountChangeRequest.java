package com.homa.customer.usecase.dto;

public record MyAccountChangeRequest(String customerId, String name, String photoReference, String phone, String address, String city, String arrivalNote) {}
