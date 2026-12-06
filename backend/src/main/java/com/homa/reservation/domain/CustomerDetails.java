package com.homa.reservation.domain;

/** The customer as a reservation keeps them from checkout (RES-8). The phone number is never kept here (RES-31). */
public record CustomerDetails(String customerId, String name, String address, String city, String arrivalNote) {}
