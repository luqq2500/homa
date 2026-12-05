package com.homa.feedback.usecase;

import com.homa.feedback.usecase.ie.HandleCustomerDataErasedIE;
import com.homa.feedback.usecase.ie.HandleReservationCompletedIE;
import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.kernel.Money;
import com.homa.testsupport.SettableClock;
import java.time.Instant;

/** Feedback with its stores in memory and a clock that starts on the Saturday the job is done. */
final class FeedbackWorld {

    static final String RESERVATION = "reservation-1";
    static final String CUSTOMER_ID = "customer-1";
    static final String CUSTOMER = "GOOGLE:google-customer";
    static final String PROVIDER = "GOOGLE:google-provider";
    static final String STRANGER = "GOOGLE:google-stranger";
    static final Instant SATURDAY_14_00 = Instant.parse("2026-12-12T06:00:00Z");

    final SettableClock clock = new SettableClock(SATURDAY_14_00);
    final InMemoryCompletedReservations reservations = new InMemoryCompletedReservations();
    final PartyRateHoma rate = new PartyRateHoma(reservations, clock);
    final StaffReadHomaRatings read = new StaffReadHomaRatings(reservations);
    final HandleReservationCompletedIE completed = new HandleReservationCompletedIE(reservations);
    final HandleCustomerDataErasedIE erased = new HandleCustomerDataErasedIE(reservations);

    void theJobIsMarkedCompleted(String reservationId) {
        completed.handle(new ReservationCompletedIE(
                "done-" + reservationId,
                SATURDAY_14_00,
                reservationId,
                CUSTOMER_ID,
                CUSTOMER,
                "provider-1",
                PROVIDER,
                Money.ofRinggit(220),
                SATURDAY_14_00.plusSeconds(86_400)));
    }

    void theCustomersDataIsErased() {
        erased.handle(new CustomerDataErasedIE("erased-1", SATURDAY_14_00, CUSTOMER_ID));
    }
}
