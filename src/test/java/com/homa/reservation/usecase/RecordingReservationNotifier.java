package com.homa.reservation.usecase;

import com.homa.reservation.usecase.port.out.ReservationNotifier;
import java.util.ArrayList;
import java.util.List;

/** Remembers everyone the Reservation context told, and what about. */
final class RecordingReservationNotifier implements ReservationNotifier {

    record Told(String account, String reservationId, String about) {}

    private final List<Told> completed = new ArrayList<>();
    private final List<Told> reminded = new ArrayList<>();

    @Override
    public void jobCompleted(String customerAccount, String reservationId, String afterPhoto) {
        completed.add(new Told(customerAccount, reservationId, afterPhoto));
    }

    @Override
    public void completionReminder(String providerAccount, String reservationId) {
        reminded.add(new Told(providerAccount, reservationId, "reminder"));
    }

    /** The customers told their job is Completed, with the photo. */
    List<Told> completed() {
        return completed;
    }

    /** The providers reminded to complete a job. */
    List<Told> reminded() {
        return reminded;
    }
}
