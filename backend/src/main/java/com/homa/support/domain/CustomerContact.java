package com.homa.support.domain;

/** A customer's details as Support sees them in a case (SUP-4), from Customer's events. Support may see the phone; a provider never does (RES-31). */
public record CustomerContact(String customerId, String name, String phone, String address, String city, String arrivalNote) {}
