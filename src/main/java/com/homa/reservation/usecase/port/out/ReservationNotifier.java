package com.homa.reservation.usecase.port.out;

/** Tells a customer or a provider something about a reservation, on their phone. */
public interface ReservationNotifier {

    /** A customer's request is waiting for the provider, who must answer by {@code deadline} (RES-15, RES-16). */
    void newRequest(String providerAccount, String reservationId, java.time.Instant deadline);

    /** The reservation is Reserved: the provider accepted, or takes reservations Instant (RES-14, RES-15). */
    void reserved(String customerAccount, String reservationId);

    /** The provider declined the request, and the customer is refunded in full (HANDLE-1). */
    void declined(String customerAccount, String reservationId);

    /** No one answered the request in time, and the customer is refunded in full (RES-17). */
    void expired(String customerAccount, String reservationId);

    /** The job is Completed. The customer is told, with the after-photo (JOB-3). */
    void jobCompleted(String customerAccount, String reservationId, String afterPhoto);

    /** The job ended and is not marked Completed yet. The provider is reminded (HANDLE-4). */
    void completionReminder(String providerAccount, String reservationId);
}
