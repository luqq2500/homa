package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.CompletionReminderRequest;
import com.homa.reservation.usecase.dto.CompletionReminderResponse;
import com.homa.reservation.usecase.port.in.CompletionReminder;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;

public final class RemindToComplete implements CompletionReminder {

    private final ReservationRepository reservations;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public RemindToComplete(ReservationRepository reservations, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public CompletionReminderResponse remind(CompletionReminderRequest request) {
        Instant now = clock.instant();
        int reminded = 0;
        for (Reservation reservation : reservations.reservedWhoseJobEndedBy(now)) {
            if (reservation.completionReminderDue(now)) {
                notifier.providerReminded(reservation);
                reservations.save(reservation.completionReminderSent());
                reminded++;
            }
        }
        return new CompletionReminderResponse(reminded);
    }
}
