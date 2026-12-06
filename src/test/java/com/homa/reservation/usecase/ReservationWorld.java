package com.homa.reservation.usecase;

import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderSchedule;
import com.homa.reservation.domain.ProviderTermsBuilder;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.usecase.dto.StartCheckoutRequest;
import com.homa.reservation.usecase.dto.StartCheckoutResponse;
import com.homa.reservation.usecase.ie.HandleCustomerDataErasedIE;
import com.homa.reservation.usecase.ie.HandleCustomerProfileChangedIE;
import com.homa.reservation.usecase.ie.HandleReportOpenedIE;
import com.homa.reservation.usecase.ie.HandleReportResolvedIE;
import com.homa.reservation.usecase.ie.HandleNoShowConfirmedIE;
import com.homa.reservation.usecase.ie.HandlePaymentConfirmedIE;
import com.homa.reservation.usecase.ie.HandleProviderSuspendedIE;
import com.homa.reservation.usecase.ie.HandleProviderCalendarSyncedIE;
import com.homa.reservation.usecase.ie.HandleProviderTermsChangedIE;
import com.homa.testsupport.SettableClock;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

/**
 * Everything the Reservation usecases are tested against: Kemas Home, Azman's provider, who takes Requests; Aisyah and
 * Mei, who live in Salak Tinggi; the clock at Monday 20:00; and every usecase wired to in-memory stores.
 */
final class ReservationWorld {

    static final String AZMAN = "GOOGLE:google-azman";
    static final String AISYAH = Scenes.aisyah().account();
    static final String MEI = Scenes.mei().account();
    static final ProviderId KEMAS_HOME = ProviderTermsBuilder.KEMAS_HOME_ID;

    final SettableClock clock = SettableClock.atStart();
    final InMemoryCheckouts checkouts = new InMemoryCheckouts();
    final InMemoryReservations reservations = new InMemoryReservations();
    final InMemoryProviderSchedules providerSchedules = new InMemoryProviderSchedules();
    final InMemoryCustomerSchedules customerSchedules = new InMemoryCustomerSchedules();
    final InMemoryProviderTerms providerTerms = new InMemoryProviderTerms();
    final InMemoryCustomerProfiles customerProfiles = new InMemoryCustomerProfiles();
    final InMemoryOpenReports openReports = new InMemoryOpenReports();
    final RecordingReservationIEPublisher publisher = new RecordingReservationIEPublisher();
    final RecordingReservationNotifier notifier = new RecordingReservationNotifier();
    final InMemoryMediaStore media = new InMemoryMediaStore();

    final CustomerStartCheckout startCheckout = new CustomerStartCheckout(
            customerProfiles, providerTerms, providerSchedules, customerSchedules, checkouts, publisher, clock);
    final HandlePaymentConfirmedIE paymentConfirmed = new HandlePaymentConfirmedIE(
            checkouts, reservations, customerProfiles, providerTerms, providerSchedules, customerSchedules, publisher,
            notifier, clock);
    final ProviderAcceptReservation accept =
            new ProviderAcceptReservation(reservations, customerProfiles, providerTerms, notifier, clock);
    final ProviderDeclineReservation decline = new ProviderDeclineReservation(
            reservations, customerProfiles, providerTerms, providerSchedules, customerSchedules, publisher, notifier, clock);
    final CustomerWithdrawReservation withdraw = new CustomerWithdrawReservation(
            reservations, customerProfiles, providerTerms, providerSchedules, customerSchedules, publisher, clock);
    final ExpireUnansweredRequests expire =
            new ExpireUnansweredRequests(
                    reservations, customerProfiles, providerTerms, providerSchedules, customerSchedules, publisher, notifier, clock);
    final CustomerQuoteCancellation quoteCancellation =
            new CustomerQuoteCancellation(reservations, customerProfiles, providerTerms, clock);
    final CustomerCancelReservation cancel = new CustomerCancelReservation(
            reservations, customerProfiles, providerTerms, providerSchedules, customerSchedules, publisher, clock);
    final ProviderCancelReservation providerCancel = new ProviderCancelReservation(
            reservations, customerProfiles, providerTerms, providerSchedules, customerSchedules, publisher, clock);
    final ProviderCompleteJob completeJob = new ProviderCompleteJob(
            reservations, customerProfiles, providerTerms, providerSchedules, customerSchedules, publisher, notifier, media, clock);
    final RemindProvidersToComplete remindToComplete =
            new RemindProvidersToComplete(reservations, providerTerms, notifier, clock);
    final ViewReservation view = new ViewReservation(reservations, customerProfiles, providerTerms, media);
    final HandleNoShowConfirmedIE noShowConfirmed =
            new HandleNoShowConfirmedIE(reservations, providerSchedules, customerSchedules, publisher, clock);
    final HandleProviderSuspendedIE providerSuspended =
            new HandleProviderSuspendedIE(reservations, providerSchedules, customerSchedules, publisher, clock);
    final SupportReadCompletionPhotos completionPhotos = new SupportReadCompletionPhotos(reservations, media);
    final HandleProviderTermsChangedIE providerTermsChanged =
            new HandleProviderTermsChangedIE(providerTerms, providerSchedules);
    final HandleProviderCalendarSyncedIE calendarSynced = new HandleProviderCalendarSyncedIE(providerSchedules);
    final HandleCustomerProfileChangedIE customerProfileChanged = new HandleCustomerProfileChangedIE(customerProfiles);
    final AnonymiseExpiredReservationData anonymise = new AnonymiseExpiredReservationData(reservations, openReports, media, clock);
    final HandleReportOpenedIE reportOpened = new HandleReportOpenedIE(openReports);
    final HandleReportResolvedIE reportResolved = new HandleReportResolvedIE(openReports);
    final HandleCustomerDataErasedIE customerDataErased = new HandleCustomerDataErasedIE(customerProfiles, reservations, media);
    final ProviderRequestAfterPhotoUpload photoUpload =
            new ProviderRequestAfterPhotoUpload(reservations, customerProfiles, providerTerms, media);

    /** Aisyah and Mei are registered, and Kemas Home takes Requests Monday to Saturday, 8:00 to 18:00. */
    ReservationWorld() {
        customerProfiles.save(Scenes.aisyah());
        customerProfiles.save(Scenes.mei());
        theProviderAnnounces(ProviderTermsBuilder.kemasHome());
    }

    /** The provider asks for a place to upload a photo of the job, and the photo arrives there. Gives the key to quote. */
    String theProviderUploadsAPhoto(String reservationId) {
        String key = photoUpload
                .requestUpload(new com.homa.reservation.usecase.dto.RequestAfterPhotoUploadRequest(
                        AZMAN, reservationId, "image/jpeg", 200_000))
                .key();
        media.uploaded(key);
        return key;
    }

    /** The provider uploads a photo of the finished job and marks it Completed with it. Gives the key of the photo. */
    String theProviderCompletesTheJob(String reservationId) {
        String key = theProviderUploadsAPhoto(reservationId);
        completeJob.complete(new com.homa.reservation.usecase.dto.CompleteJobRequest(AZMAN, reservationId, java.util.List.of(key)));
        return key;
    }

    /** The terms Reservation knows of a provider, with the working hours of Monday to Saturday. */
    void theProviderAnnounces(ProviderTermsBuilder terms) {
        providerTerms.save(terms.build());
        ProviderSchedule schedule = providerSchedules.load(terms.id());
        schedule.updateWorkingHours(clock.instant(), ProviderTermsBuilder.MONDAY_TO_SATURDAY);
        providerSchedules.save(schedule);
    }

    /** Kitchen cleaning and laundry folding on Saturday, from {@code startHour}, for {@code hours} hours. */
    StartCheckoutResponse startsACheckout(CustomerProfile customer, ProviderId provider, int startHour, int hours, int helpers) {
        return startCheckout.startCheckout(new StartCheckoutRequest(
                customer.account(),
                provider.value(),
                Set.of("kitchen cleaning", "laundry folding"),
                Scenes.SATURDAY,
                LocalTime.of(startHour, 0),
                hours * 60L,
                helpers));
    }

    /** Aisyah's checkout from the example: Saturday 10:00, 4 hours, 2 helpers, RM220. */
    StartCheckoutResponse theCustomerStartsHerCheckout() {
        return startsACheckout(Scenes.aisyah(), KEMAS_HOME, 10, 4, 2);
    }

    void paymentIsConfirmed(String checkoutId) {
        paymentConfirmed.handle(
                new PaymentConfirmedIE(UUID.randomUUID().toString(), clock.instant(), checkoutId, clock.instant()));
    }

    /** Aisyah starts her checkout and pays for it. */
    String theCustomerPays() {
        String checkoutId = theCustomerStartsHerCheckout().checkoutId();
        paymentIsConfirmed(checkoutId);
        return checkoutId;
    }

    /** Aisyah pays, and Kemas Home accepts. The clock moves to Saturday {@code hour}:{@code minute} in Malaysia. */
    String aisyahsJobIsReservedAndTheClockMovesToSaturday(int hour, int minute) {
        String reservationId = theCustomerPays();
        accept.accept(new com.homa.reservation.usecase.dto.AcceptReservationRequest(AZMAN, reservationId));
        clock.advance(java.time.Duration.between(clock.instant(), Scenes.saturdayAt(hour, minute)));
        return reservationId;
    }

    /** Aisyah pays and Kemas Home accepts, and the clock stays where it is. */
    String aisyahsJobIsReserved() {
        String reservationId = theCustomerPays();
        accept.accept(new com.homa.reservation.usecase.dto.AcceptReservationRequest(AZMAN, reservationId));
        return reservationId;
    }

    void clockMovesTo(java.time.Instant instant) {
        clock.advance(java.time.Duration.between(clock.instant(), instant));
    }

    Reservation reservation(String id) {
        return reservations.find(new ReservationId(id)).orElseThrow();
    }
}
