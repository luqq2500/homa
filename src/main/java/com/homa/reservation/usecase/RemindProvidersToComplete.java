package com.homa.reservation.usecase;

import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.port.in.CompletionReminder;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * A job not yet marked Completed reminds its provider at the job end and 2 hours later. The payout waits until the job
 * is marked (HANDLE-4).
 */
public final class RemindProvidersToComplete implements CompletionReminder {

    private final ReservationRepository reservations;
    private final ProviderTermsRepository providers;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public RemindProvidersToComplete(
            ReservationRepository reservations,
            ProviderTermsRepository providers,
            ReservationNotifier notifier,
            Clock clock) {
        this.reservations = reservations;
        this.providers = providers;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public int remind() {
        Instant now = clock.instant();
        int reminded = 0;
        for (Reservation reservation : reservations.findOverdueForCompletion(now)) {
            Optional<String> account =
                    providers.find(reservation.checkout().providerId()).map(ProviderTerms::providerAccount);
            if (account.isPresent()) {
                reservation.completionReminderSent(now);
                reservations.save(reservation);
                notifier.completionReminder(account.get(), reservation.id().value());
                reminded++;
            }
        }
        return reminded;
    }
}
