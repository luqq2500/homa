package com.homa.reservation.infra.transport.client;

import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.shared.push.PushSender;

/** Tells customers and providers about their reservations, by push notification. */
public final class PushReservationNotifier implements ReservationNotifier {

    private final PushSender push;

    public PushReservationNotifier(PushSender push) {
        this.push = push;
    }

    @Override
    public void jobCompleted(String customerAccount, String reservationId, String afterPhoto) {
        push.send(customerAccount, "Your job is Completed. After-photo: " + afterPhoto + ". Reservation " + reservationId + ".");
    }

    @Override
    public void completionReminder(String providerAccount, String reservationId) {
        push.send(providerAccount, "The job for reservation " + reservationId + " has ended. Mark it Completed with an after-photo.");
    }
}
