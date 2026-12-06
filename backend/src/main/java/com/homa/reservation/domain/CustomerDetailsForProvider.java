package com.homa.reservation.domain;

/**
 * What a provider sees of a customer (RES-31): the name and city from Requested, and the full address and arrival note
 * from Reserved. The phone number is never here: they talk in the reservation's chat.
 */
public record CustomerDetailsForProvider(String name, String city, String address, String arrivalNote) {}
