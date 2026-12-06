package com.homa.support.usecase;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.kernel.Money;
import com.homa.support.usecase.dto.FileReportRequest;
import com.homa.support.usecase.dto.FileReportResponse;
import com.homa.support.usecase.dto.RequestReportPhotoUploadRequest;
import com.homa.support.usecase.ie.HandleCustomerDataErasedIE;
import com.homa.support.usecase.ie.HandleReservationEndedIE;
import com.homa.support.usecase.ie.HandleReservationRequestedIE;
import com.homa.testsupport.SettableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Everything the Support usecases are tested against: a customer and a provider who each have an account; their
 * Saturday job, 10:00 to 14:00, whose Protection Window ends on Sunday at 14:00; the clock at Monday 20:00; and every
 * usecase wired to in-memory stores.
 */
final class SupportWorld {

    static final String CUSTOMER = "GOOGLE:google-customer";
    static final String PROVIDER = "GOOGLE:google-provider";
    static final String STRANGER = "GOOGLE:google-stranger";
    static final String PROVIDER_ID = "provider-1";
    static final String RESERVATION = "reservation-1";
    static final Instant SATURDAY_10_00 = Instant.parse("2026-12-12T02:00:00Z");
    static final Instant SATURDAY_10_10 = Instant.parse("2026-12-12T02:10:00Z");
    static final Instant SATURDAY_14_00 = Instant.parse("2026-12-12T06:00:00Z");
    static final Instant SUNDAY_14_00 = Instant.parse("2026-12-13T06:00:00Z");

    final SettableClock clock = SettableClock.atStart();
    final InMemoryReports reports = new InMemoryReports();
    final InMemoryReservationFacts facts = new InMemoryReservationFacts();
    final InMemorySuspensions suspensions = new InMemorySuspensions();
    final InMemoryIncidents incidents = new InMemoryIncidents();
    final RecordingSupportIEPublisher publisher = new RecordingSupportIEPublisher();
    final InMemoryMediaStore media = new InMemoryMediaStore();

    final PartyFileReport fileReport = new PartyFileReport(facts, reports, publisher, media, clock);
    final PartyRequestReportPhotoUpload photoUpload = new PartyRequestReportPhotoUpload(facts, media);
    final PartyAnswerReport answerReport = new PartyAnswerReport(reports, facts, media, clock);
    final SupportResolveReport resolveReport = new SupportResolveReport(reports, publisher, clock);
    final SupportConfirmNoShow confirmNoShow = new SupportConfirmNoShow(reports, facts, incidents, publisher, clock);
    final SupportSuspendProvider suspendProvider = new SupportSuspendProvider(facts, suspensions, publisher, clock);
    final SupportLiftSuspension liftSuspension = new SupportLiftSuspension(suspensions, publisher, clock);
    final SupportReviewProvider reviewProvider = new SupportReviewProvider(facts, incidents, suspensions);
    final HandleReservationRequestedIE reservationRequested = new HandleReservationRequestedIE(facts);
    final HandleReservationEndedIE reservationEnded = new HandleReservationEndedIE(facts, incidents);
    final AnonymiseExpiredReservationData anonymise = new AnonymiseExpiredReservationData(reports, facts, media, clock);
    final HandleCustomerDataErasedIE customerDataErased = new HandleCustomerDataErasedIE(facts, reports, media);

    /** The customer's Saturday job is Requested, so Support knows it. */
    void theSaturdayJobIsRequested() {
        theJobIsRequested(RESERVATION);
    }

    void theJobIsRequested(String reservationId) {
        reservationRequested.handle(new ReservationRequestedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                reservationId,
                "customer-1",
                CUSTOMER,
                PROVIDER_ID,
                PROVIDER,
                SATURDAY_10_00,
                SATURDAY_14_00,
                SUNDAY_14_00));
    }

    /** The reservation ended at the clock's time, without being completed. */
    void theJobEnds(String reservationId, String cause, boolean beforeTheJobStarted) {
        reservationEnded.handle(new ReservationEndedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                reservationId,
                "customer-1",
                PROVIDER_ID,
                "CANCELLED",
                cause,
                Money.ofRinggit(220),
                Money.ofSen(0),
                SUNDAY_14_00,
                beforeTheJobStarted));
    }

    FileReportResponse theCustomerReportsTheProviderDidNotCome() {
        return fileReport.file(new FileReportRequest(
                CUSTOMER, RESERVATION, "PROVIDER_NO_SHOW", "Nobody came", null, null, null));
    }

    /** A party asks for a place to upload a photo for the reservation, and the photo arrives there. Gives the key to quote. */
    String uploadsAPhoto(String account, String reservationId) {
        String key = photoUpload
                .requestUpload(new RequestReportPhotoUploadRequest(account, reservationId, "image/jpeg", 200_000))
                .key();
        media.uploaded(key);
        return key;
    }

    void clockMovesTo(Instant instant) {
        clock.advance(Duration.between(clock.instant(), instant));
    }
}
