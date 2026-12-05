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
    public void newRequest(String providerAccount, String reservationId, java.time.Instant deadline) {
        push.send(providerAccount, "New request " + reservationId + ". Answer it before " + deadline + ".");
    }

    @Override
    public void reserved(String customerAccount, String reservationId) {
        push.send(customerAccount, "Your reservation " + reservationId + " is Reserved.");
    }

    @Override
    public void declined(String customerAccount, String reservationId) {
        push.send(customerAccount, "Your request " + reservationId + " was declined. You are refunded in full.");
    }

    @Override
    public void expired(String customerAccount, String reservationId) {
        push.send(customerAccount, "Your request " + reservationId + " got no answer in time. You are refunded in full.");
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
