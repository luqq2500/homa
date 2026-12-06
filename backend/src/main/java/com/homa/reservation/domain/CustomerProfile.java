package com.homa.reservation.domain;

/** A customer's profile as Reservation knows it from Customer's events: what checkout needs (RES-1, RES-8). A phone number is never kept (RES-31). */
public record CustomerProfile(String customerId, String name, String address, String city, String arrivalNote, boolean phoneVerified) {

    public CustomerDetails details() {
        return new CustomerDetails(customerId, name, address, city, arrivalNote);
    }
}
