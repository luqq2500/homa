package com.homa.ie.events;

import com.homa.ie.port.CustomerIE;
import java.time.Instant;

/**
 * Support deleted a customer's account on the customer's request. Reservation, Chat, Support and Feedback delete or
 * anonymise what they hold about the customer. Payment keeps its payment records for 7 years (Compliance).
 */
public record CustomerDataErasedIE(String eventId, Instant occurredAt, String customerId) implements CustomerIE {}
