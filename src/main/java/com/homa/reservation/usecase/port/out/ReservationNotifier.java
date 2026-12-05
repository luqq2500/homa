package com.homa.reservation.usecase.port.out;

/** Tells a customer or a provider something about a reservation, on their phone. */
public interface ReservationNotifier {

    /** The job is Completed. The customer is told, with the after-photo (JOB-3). */
    void jobCompleted(String customerAccount, String reservationId, String afterPhoto);

    /** The job ended and is not marked Completed yet. The provider is reminded (HANDLE-4). */
    void completionReminder(String providerAccount, String reservationId);
}
