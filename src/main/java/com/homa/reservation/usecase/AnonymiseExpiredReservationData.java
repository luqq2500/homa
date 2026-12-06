package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.port.in.ReservationDataAnonymiser;
import com.homa.reservation.usecase.port.out.MediaStore;
import com.homa.reservation.usecase.port.out.OpenReports;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Twelve months after a reservation's Protection Window ends, its address, arrival note and photos are cleared, and the
 * photo files are deleted. The IDs and money stay. A reservation in an open report is skipped until the report is resolved (Compliance).
 */
public final class AnonymiseExpiredReservationData implements ReservationDataAnonymiser {

    /** No reservation is due before its job ended a year ago: twelve months after a window that ends after the job. */
    private static final Duration SHORTEST_RETENTION = Duration.ofDays(365);

    private final ReservationRepository reservations;
    private final OpenReports openReports;
    private final MediaStore media;
    private final Clock clock;

    public AnonymiseExpiredReservationData(
            ReservationRepository reservations, OpenReports openReports, MediaStore media, Clock clock) {
        this.reservations = reservations;
        this.openReports = openReports;
        this.media = media;
        this.clock = clock;
    }

    @Override
    public int anonymise() {
        Instant now = clock.instant();
        int cleared = 0;
        for (Reservation reservation : reservations.findHoldingAddressWithJobEndedBy(now.minus(SHORTEST_RETENTION))) {
            List<String> photos = reservation.afterPhotos();
            if (reservation.anonymise(now, openReports.anyOpenAbout(reservation.id()))) {
                photos.forEach(media::delete);
                reservations.save(reservation);
                cleared++;
            }
        }
        return cleared;
    }
}
