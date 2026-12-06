package com.homa.ie.events;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A customer's profile changed or was first completed: the address for checkout (RES-1, RES-8), the name for the provider (RES-31), the phone for Support's cases (SUP-4). The phone is only here for Support; Reservation never keeps it (RES-31). A reservation is made only once the phone is verified (CUS-3). */
public record CustomerProfileChangedIE(UUID eventId, Instant occurredAt, String customerId, String name, String phone, boolean phoneVerified, String address, String city, String arrivalNote) implements IntegrationEvent {}
