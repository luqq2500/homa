package com.homa.support.usecase;

import com.homa.support.domain.Report;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.usecase.port.in.ReservationDataAnonymiser;
import com.homa.support.usecase.port.out.MediaStore;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Twelve months after a reservation's Protection Window ends, what its resolved reports say, and their photos, are
 * removed. A report that is still open is kept whole until it is resolved (Compliance).
 */
public final class AnonymiseExpiredReservationData implements ReservationDataAnonymiser {

    /** No report is due before it was filed a year ago: it is filed inside the window, and twelve months is at least 365 days. */
    private static final Duration SHORTEST_RETENTION = Duration.ofDays(365);

    private final ReportRepository reports;
    private final ReservationFactsRepository reservations;
    private final MediaStore media;
    private final Clock clock;

    public AnonymiseExpiredReservationData(
            ReportRepository reports, ReservationFactsRepository reservations, MediaStore media, Clock clock) {
        this.reports = reports;
        this.reservations = reservations;
        this.media = media;
        this.clock = clock;
    }

    @Override
    public int anonymise() {
        Instant now = clock.instant();
        int cleared = 0;
        for (Report report : reports.findResolvedHoldingContentFiledBy(now.minus(SHORTEST_RETENTION))) {
            ReservationFacts reservation = reservations.find(report.reservationId()).orElse(null);
            List<String> photos = report.photos();
            if (reservation != null && report.anonymise(now, reservation.personalDataExpiresAt())) {
                photos.forEach(media::delete);
                reports.save(report);
                cleared++;
            }
        }
        return cleared;
    }
}
