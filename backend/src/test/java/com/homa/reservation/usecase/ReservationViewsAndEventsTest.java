package com.homa.reservation.usecase;

import static com.homa.reservation.domain.ReservationFixtures.VALUES;
import static com.homa.reservation.domain.ReservationFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.CustomerDeletedIE;
import com.homa.ie.events.CustomerDeletionRequestedIE;
import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.CustomerReservationsClosedIE;
import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.ie.events.ReportOpenedIE;
import com.homa.ie.events.ReportResolvedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.AcceptancePolicy;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerDetails;
import com.homa.reservation.domain.ProviderCapacity;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.Reservation.Status;
import com.homa.reservation.domain.ReservationFixtures;
import com.homa.reservation.usecase.dto.MyReservationsRequest;
import com.homa.reservation.usecase.dto.ProviderReservationRequest;
import com.homa.reservation.usecase.dto.RequestInboxRequest;
import com.homa.reservation.usecase.dto.ReservationAnonymisationRequest;
import com.homa.reservation.usecase.exception.NotYourReservation;
import com.homa.reservation.usecase.ie.HandleCustomerDeletedIE;
import com.homa.reservation.usecase.ie.HandleCustomerDeletionRequestedIE;
import com.homa.reservation.usecase.ie.HandleCustomerProfileChangedIE;
import com.homa.reservation.usecase.ie.HandleProviderCalendarSyncedIE;
import com.homa.reservation.usecase.ie.HandleProviderSuspendedIE;
import com.homa.reservation.usecase.ie.HandleProviderTermsChangedIE;
import com.homa.reservation.usecase.ie.HandleReportOpenedIE;
import com.homa.reservation.usecase.ie.HandleReportResolvedIE;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReservationViewsAndEventsTest {

    private final ReservationWorld world = new ReservationWorld();

    /** Another customer's reservation of the same provider on a given day, 1 helper for 2 hours from 8:00, made at Monday 20:00. */
    private Reservation seedOther(String id, String customerId, int day, boolean accepted) {
        ProviderCapacity capacity = world.capacities.get("kemas-home");
        TimeInterval job = new TimeInterval(at(day, 8, 0), at(day, 10, 0));
        CustomerDetails customer = new CustomerDetails(customerId, customerId, "address", "Cyberjaya", "note");
        Checkout checkout = Checkout.start(id, customer, capacity.terms(), Set.of("kitchen cleaning"), job, 1, capacity, at(7, 19, 58), VALUES);
        Reservation reservation = Reservation.requested(checkout, at(7, 20, 0));
        return world.seed(accepted ? reservation.accept(at(7, 21, 0)) : reservation);
    }

    // ---- what people see (RES-17, RES-29, RES-30, RES-31) ---------------------------------------------------------

    @Test
    @Tag("RES-29")
    void listsUpcomingFirstWithStatusProviderJobTimeAndTotal() {
        // Aisyah sees her Saturday reservation as Requested on Monday.
        world.seedRequested();
        seedOther("res-later", "aisyah", 15, false);
        seedOther("res-sooner", "aisyah", 10, true);
        world.now = at(7, 21, 0);

        var response = new ViewMyReservations(world.reservationRepository, world.clock).view(new MyReservationsRequest("aisyah"));

        assertThat(response.reservations()).extracting(i -> i.reservationId()).containsExactly("res-sooner", "res-1", "res-later");
        assertThat(response.reservations().get(1)).satisfies(item -> {
            assertThat(item.providerId()).isEqualTo("kemas-home");
            assertThat(item.status()).isEqualTo("REQUESTED");
            assertThat(item.jobStart()).isEqualTo(at(12, 10, 0));
            assertThat(item.jobEnd()).isEqualTo(at(12, 14, 0));
            assertThat(item.total()).isEqualTo(Money.ofSen(22000));
        });
        assertThat(response.reservations().get(0).status()).isEqualTo("RESERVED");
    }

    @Test
    @Tag("RES-29")
    void reservationsWhoseJobIsOverFollowTheUpcomingOnesMostRecentFirst() {
        world.seedReserved();
        seedOther("res-old", "aisyah", 8, true);
        seedOther("res-older", "aisyah", 9, true);
        world.now = at(12, 15, 0);

        var response = new ViewMyReservations(world.reservationRepository, world.clock).view(new MyReservationsRequest("aisyah"));

        assertThat(response.reservations()).extracting(i -> i.reservationId()).containsExactly("res-1", "res-older", "res-old");
    }

    @Test
    @Tag("RES-29")
    void aCustomerSeesOnlyTheirOwnReservations() {
        world.seedRequested();

        assertThat(new ViewMyReservations(world.reservationRepository, world.clock).view(new MyReservationsRequest("mei")).reservations()).isEmpty();
    }

    @Test
    @Tag("RES-30")
    void listsRequestedSoonestDeadlineFirst() {
        // Azman sees Aisyah's request at the top, marked "Accept by Tuesday 20:00".
        world.seedRequested();
        Reservation later = world.seed(reservationRequestedAt("res-later", "mei", at(8, 8, 0)));
        seedOther("res-reserved", "someone", 14, true);

        var inbox = new ViewRequestInbox(world.reservationRepository).view(new RequestInboxRequest("kemas-home"));

        assertThat(inbox.requests()).extracting(i -> i.reservationId()).containsExactly("res-1", later.id());
        assertThat(inbox.requests().get(0)).satisfies(item -> {
            assertThat(item.customerName()).isEqualTo("Aisyah");
            assertThat(item.city()).isEqualTo("Salak Tinggi");
            assertThat(item.acceptBy()).isEqualTo(at(8, 20, 0));
            assertThat(item.helpers()).isEqualTo(2);
            assertThat(item.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
            assertThat(item.jobStart()).isEqualTo(at(12, 10, 0));
            assertThat(item.jobEnd()).isEqualTo(at(12, 14, 0));
            assertThat(item.total()).isEqualTo(Money.ofSen(22000));
        });
        assertThat(new ViewRequestInbox(world.reservationRepository).view(new RequestInboxRequest("other")).requests()).isEmpty();
    }

    private Reservation reservationRequestedAt(String id, String customerId, Instant requestedAt) {
        ProviderCapacity capacity = ProviderCapacity.of(ReservationFixtures.kemasHome());
        CustomerDetails customer = new CustomerDetails(customerId, customerId, "address", "Cyberjaya", "note");
        TimeInterval job = new TimeInterval(at(14, 8, 0), at(14, 10, 0));
        Checkout checkout = Checkout.start(id, customer, capacity.terms(), Set.of("kitchen cleaning"), job, 1, capacity, requestedAt.minusSeconds(120), VALUES);
        return Reservation.requested(checkout, requestedAt);
    }

    @Test
    @Tag("RES-17")
    @Tag("RES-31")
    void showsHelperCountJobStartAndCustomerDetailsByStatus() {
        // On Monday 20:00 Azman sees "Aisyah, Salak Tinggi". After he accepts, he sees her address and "Guardhouse: say unit B-12-3".
        world.seedRequested();
        ViewProviderReservation viewer = new ViewProviderReservation(world.reservationRepository);

        var requested = viewer.view(new ProviderReservationRequest("kemas-home", "res-1"));
        assertThat(requested.status()).isEqualTo("REQUESTED");
        assertThat(requested.helpers()).isEqualTo(2);
        assertThat(requested.jobStart()).isEqualTo(at(12, 10, 0));
        assertThat(requested.jobEnd()).isEqualTo(at(12, 14, 0));
        assertThat(requested.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
        assertThat(requested.total()).isEqualTo(Money.ofSen(22000));
        assertThat(requested.acceptBy()).isEqualTo(at(8, 20, 0));
        assertThat(requested.customerName()).isEqualTo("Aisyah");
        assertThat(requested.city()).isEqualTo("Salak Tinggi");
        assertThat(requested.address()).isNull();
        assertThat(requested.arrivalNote()).isNull();

        world.reservations.put("res-1", world.reservations.get("res-1").accept(at(7, 22, 0)));
        var reserved = viewer.view(new ProviderReservationRequest("kemas-home", "res-1"));
        assertThat(reserved.status()).isEqualTo("RESERVED");
        assertThat(reserved.address()).isEqualTo("12 Jalan Salak, Salak Tinggi");
        assertThat(reserved.arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");

        assertThatThrownBy(() -> viewer.view(new ProviderReservationRequest("other", "res-1"))).isInstanceOf(NotYourReservation.class);
    }

    // ---- reports (RPT-6, RPT-7, RPT-10) -----------------------------------------------------------------------------

    private HandleReportResolvedIE reportResolvedHandler() {
        return new HandleReportResolvedIE(world.reservationRepository, world.ender, world.notifier, world.clock);
    }

    private ReportResolvedIE resolved(String outcome) {
        return new ReportResolvedIE(UUID.randomUUID(), at(12, 11, 0), "report-1", "res-1", outcome);
    }

    @Test
    @Tag("RPT-6")
    @Tag("RPT-7")
    void appliesConfirmedProviderNoShowOutcome() {
        // Aisyah reports at 10:10 and Support confirms: she gets RM220 back.
        world.seedReserved();
        new HandleReportOpenedIE(world.reservationRepository).handle(new ReportOpenedIE(UUID.randomUUID(), at(12, 10, 10), "report-1", "res-1", "CUSTOMER", "PROVIDER_NO_SHOW"));
        assertThat(world.reservations.get("res-1").openReports()).isEqualTo(1);
        world.now = at(12, 11, 0);

        reportResolvedHandler().handle(resolved("PROVIDER_NO_SHOW_CONFIRMED"));

        Reservation cancelled = world.reservations.get("res-1");
        assertThat(cancelled.status()).isEqualTo(Status.CANCELLED);
        assertThat(cancelled.openReports()).isZero();
        ReservationEndedIE ended = world.onlyPublished(ReservationEndedIE.class);
        assertThat(ended.cause()).isEqualTo("PROVIDER_NO_SHOW");
        assertThat(ended.refundToCustomer()).isEqualTo(Money.ofSen(22000));
        assertThat(ended.endedBeforeJobStart()).isFalse();
        assertThat(world.notices).containsExactly("both told report outcome res-1");
        assertThat(world.capacities.get("kemas-home").holds()).isEmpty();
    }

    @Test
    @Tag("RPT-7")
    void aProviderNoShowIsConfirmedEvenAfterCompleted() {
        world.seedReserved();
        world.reservations.put("res-1", world.reservations.get("res-1").complete(at(12, 14, 0), List.of("old-photo")).reportOpened());
        world.now = at(13, 9, 0);

        reportResolvedHandler().handle(resolved("PROVIDER_NO_SHOW_CONFIRMED"));

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.CANCELLED);
        assertThat(world.onlyPublished(ReservationEndedIE.class).refundToCustomer()).isEqualTo(Money.ofSen(22000));
    }

    @Test
    @Tag("RPT-10")
    void appliesConfirmedCustomerNoShowOutcome() {
        // At 10:10 Azman reports with Siti's photo of the door. Support confirms: Aisyah pays RM70 and gets RM150 back.
        world.seedReserved();
        world.now = at(12, 11, 0);

        reportResolvedHandler().handle(resolved("CUSTOMER_NO_SHOW_CONFIRMED"));

        ReservationEndedIE ended = world.onlyPublished(ReservationEndedIE.class);
        assertThat(ended.cause()).isEqualTo("CUSTOMER_NO_SHOW");
        assertThat(ended.refundToCustomer()).isEqualTo(Money.ofSen(15000));
        assertThat(ended.earnedByProvider()).isEqualTo(Money.ofSen(7000));
        assertThat(world.notices).containsExactly("both told report outcome res-1");
    }

    @Test
    @Tag("RPT-11")
    void anyOtherReportJustStopsBeingOpen() {
        world.seedReserved();
        world.reservations.put("res-1", world.reservations.get("res-1").reportOpened());

        reportResolvedHandler().handle(resolved("OTHER"));

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.RESERVED);
        assertThat(world.reservations.get("res-1").openReports()).isZero();
        assertThat(world.events).isEmpty();
        assertThat(world.notices).isEmpty();
    }

    @Test
    @Tag("RPT-11")
    void reportsOfUnknownReservationsAreIgnored() {
        new HandleReportOpenedIE(world.reservationRepository).handle(new ReportOpenedIE(UUID.randomUUID(), at(12, 10, 10), "r", "nobody", "CUSTOMER", "OTHER"));
        reportResolvedHandler().handle(new ReportResolvedIE(UUID.randomUUID(), at(12, 11, 0), "r", "nobody", "PROVIDER_NO_SHOW_CONFIRMED"));

        assertThat(world.reservations).isEmpty();
        assertThat(world.events).isEmpty();
    }

    // ---- suspension (RPT-13) ----------------------------------------------------------------------------------

    @Test
    @Tag("RPT-13")
    void cancelsEveryReservationAndNotifiesItsCustomers() {
        // Kemas Home is suspended on Thursday: Aisyah's Saturday reservation is cancelled and she gets RM220 back.
        world.seedReserved();
        seedOther("res-requested", "mei", 14, false);
        Reservation done = seedOther("res-done", "someone", 8, true);
        world.reservations.put(done.id(), done.complete(at(8, 10, 0), List.of("p")));
        world.capacities.put("kemas-home", world.capacities.get("kemas-home").release("res-done"));
        world.now = at(10, 9, 0);

        new HandleProviderSuspendedIE(world.reservationRepository, world.ender, world.notifier, world.clock)
                .handle(new ProviderSuspendedIE(UUID.randomUUID(), world.now, "kemas-home", "report-1"));

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.CANCELLED);
        assertThat(world.reservations.get("res-requested").status()).isEqualTo(Status.CANCELLED);
        assertThat(world.reservations.get("res-done").status()).isEqualTo(Status.COMPLETED);
        assertThat(world.published(ReservationEndedIE.class)).hasSize(2).allSatisfy(e -> {
            assertThat(e.cause()).isEqualTo("PROVIDER_SUSPENDED");
            assertThat(e.earnedByProvider()).isEqualTo(Money.ofSen(0));
        });
        assertThat(world.notices).containsExactlyInAnyOrder("both told suspension res-1", "both told suspension res-requested");
        assertThat(world.capacities.get("kemas-home").holds()).isEmpty();
    }

    @Test
    @Tag("RPT-13")
    void aReservationWhoseJobAlreadyEndedIsLeftForTheProviderToComplete() {
        world.seedReserved();
        world.now = at(12, 15, 0);

        new HandleProviderSuspendedIE(world.reservationRepository, world.ender, world.notifier, world.clock)
                .handle(new ProviderSuspendedIE(UUID.randomUUID(), world.now, "kemas-home", "report-1"));

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.RESERVED);
        assertThat(world.events).isEmpty();
    }

    // ---- Provider and Customer events keep the read models up to date (PRV-16, CUS-5) ---------------------------

    @Test
    @Tag("PRV-16")
    void updatesReadModelWithoutTouchingHolds() {
        world.seedReserved();
        ProviderTermsChangedIE oneHelper = termsEvent(false, 1, 45);

        new HandleProviderTermsChangedIE(world.capacityRepository).handle(oneHelper);

        ProviderCapacity capacity = world.capacities.get("kemas-home");
        assertThat(capacity.terms().activeHelpers()).isEqualTo(1);
        assertThat(capacity.terms().reservable()).isFalse();
        assertThat(capacity.terms().buffer()).isEqualTo(Duration.ofMinutes(45));
        assertThat(capacity.terms().policy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertThat(capacity.terms().hourlyRate()).isEqualTo(Money.ofSen(2600));
        assertThat(capacity.terms().travelFee()).isEqualTo(Money.ofSen(2100));
        assertThat(capacity.terms().minimumNotice()).isEqualTo(Duration.ofMinutes(90));
        assertThat(capacity.terms().minimumHelpers()).isEqualTo(1);
        assertThat(capacity.terms().minimumDuration()).isEqualTo(Duration.ofMinutes(60));
        assertThat(capacity.terms().jobs()).containsExactly("kitchen cleaning");
        assertThat(capacity.terms().tools()).containsExactly("vacuum");
        assertThat(capacity.terms().cities()).containsExactly("Cyberjaya");
        assertThat(capacity.terms().workingHours()).containsOnlyKeys(java.time.DayOfWeek.MONDAY);
        assertThat(capacity.holds()).hasSize(1);
    }

    @Test
    @Tag("CAL-1")
    void aProviderWeHadNotHeardOfIsKnownOnceItsTermsArrive() {
        new HandleProviderTermsChangedIE(world.capacityRepository).handle(newProviderTerms());

        assertThat(world.capacities).containsKey("new-provider");
        assertThat(world.capacities.get("new-provider").holds()).isEmpty();
    }

    @Test
    @Tag("CAL-1")
    void syncedEventsAreKeptInTheReadModel() {
        TimeInterval appointment = new TimeInterval(at(8, 14, 0), at(8, 16, 0));

        new HandleProviderCalendarSyncedIE(world.capacityRepository)
                .handle(new ProviderCalendarSyncedIE(UUID.randomUUID(), at(7, 9, 0), "kemas-home", List.of(appointment)));
        new HandleProviderCalendarSyncedIE(world.capacityRepository)
                .handle(new ProviderCalendarSyncedIE(UUID.randomUUID(), at(7, 9, 0), "nobody", List.of(appointment)));

        assertThat(world.capacities.get("kemas-home").busyBlocks()).containsExactly(appointment);
        assertThat(world.capacities).doesNotContainKey("nobody");
    }

    @Test
    @Tag("CUS-5")
    void aChangedAddressLeavesAReservationAlreadyMadeAtItsOldAddress() {
        // Aisyah moves to Cyberjaya on Thursday and changes her address. Her Saturday reservation still goes to Salak Tinggi.
        world.seedRequested();

        new HandleCustomerProfileChangedIE(world.profileRepository).handle(new CustomerProfileChangedIE(
                UUID.randomUUID(), at(10, 9, 0), "aisyah", "Aisyah", "012-345 6789", true, "5 Jalan Cyber", "Cyberjaya", "Gate 2"));

        assertThat(world.profiles.get("aisyah").city()).isEqualTo("Cyberjaya");
        assertThat(world.profiles.get("aisyah").address()).isEqualTo("5 Jalan Cyber");
        assertThat(world.profiles.get("aisyah").arrivalNote()).isEqualTo("Gate 2");
        assertThat(world.profiles.get("aisyah").name()).isEqualTo("Aisyah");
        assertThat(world.profiles.get("aisyah").phoneVerified()).isTrue();
        assertThat(world.reservations.get("res-1").checkout().customer().city()).isEqualTo("Salak Tinggi");
        assertThat(world.profiles.get("aisyah").toString()).doesNotContain("012-345 6789");
    }

    private ProviderTermsChangedIE newProviderTerms() {
        ProviderTermsChangedIE e = termsEvent(true, 2, 30);
        return new ProviderTermsChangedIE(e.eventId(), e.occurredAt(), "new-provider", e.reservable(), e.jobs(), e.tools(), e.cities(), e.hourlyRate(),
                e.travelFee(), e.acceptancePolicy(), e.minimumNoticeMinutes(), e.minimumHelpers(), e.minimumDurationMinutes(), e.workingHours(),
                e.bufferMinutes(), e.activeHelpers());
    }

    private ProviderTermsChangedIE termsEvent(boolean reservable, int activeHelpers, long bufferMinutes) {
        return new ProviderTermsChangedIE(UUID.randomUUID(), at(7, 21, 0), "kemas-home", reservable, Set.of("kitchen cleaning"), Set.of("vacuum"),
                Set.of("Cyberjaya"), Money.ofSen(2600), Money.ofSen(2100), "INSTANT", 90, 1, 60,
                List.of(new ProviderTermsChangedIE.WorkingDay("MONDAY", "09:00", "17:00")), bufferMinutes, activeHelpers);
    }

    // ---- deleting an account (CUS-7) ----------------------------------------------------------------------------

    private HandleCustomerDeletionRequestedIE deletionHandler() {
        return new HandleCustomerDeletionRequestedIE(world.reservationRepository, world.ender, world.notifier, world.publisher, world.clock);
    }

    @Test
    @Tag("CUS-7")
    void withdrawsOrCancelsEachOpenReservationWithUsualOutcome() {
        // Aisyah deletes her account on Friday 22:00. Her Saturday reservation is cancelled: she pays RM50 and gets RM170 back.
        world.seedReserved();
        seedOther("res-requested", "aisyah", 14, false);
        world.now = at(11, 22, 0);

        deletionHandler().handle(new CustomerDeletionRequestedIE(UUID.randomUUID(), world.now, "aisyah"));

        assertThat(world.reservations.get("res-requested").status()).isEqualTo(Status.WITHDRAWN);
        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.CANCELLED);
        ReservationEndedIE cancelled = world.published(ReservationEndedIE.class).stream().filter(e -> e.reservationId().equals("res-1")).findFirst().orElseThrow();
        assertThat(cancelled.refundToCustomer()).isEqualTo(Money.ofSen(17000));
        assertThat(cancelled.earnedByProvider()).isEqualTo(Money.ofSen(5000));
        assertThat(world.notices).containsExactlyInAnyOrder("provider told WITHDRAWN res-requested", "provider told CANCELLED res-1");
    }

    @Test
    @Tag("CUS-7")
    void publishesReservationsClosedOnceNoneIsOpen() {
        world.seedReserved();
        world.now = at(11, 22, 0);

        deletionHandler().handle(new CustomerDeletionRequestedIE(UUID.randomUUID(), world.now, "aisyah"));

        CustomerReservationsClosedIE closed = world.onlyPublished(CustomerReservationsClosedIE.class);
        assertThat(closed.customerId()).isEqualTo("aisyah");
        assertThat(closed.occurredAt()).isEqualTo(at(11, 22, 0));
    }

    @Test
    @Tag("CUS-7")
    void doesNotCloseWhileAReservationWhoseJobEndedIsStillWaitingToBeCompleted() {
        world.seedReserved();
        world.now = at(12, 15, 0);

        deletionHandler().handle(new CustomerDeletionRequestedIE(UUID.randomUUID(), world.now, "aisyah"));

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.RESERVED);
        assertThat(world.published(CustomerReservationsClosedIE.class)).isEmpty();
    }

    @Test
    @Tag("CUS-7")
    void aDeletedCustomersReservationsAreAnonymisedAndTheMoneyStays() {
        world.seedRequested();
        world.reservations.put("res-1", world.reservations.get("res-1").withdraw(at(7, 21, 0)));

        new HandleCustomerDeletedIE(world.reservationRepository, world.profileRepository)
                .handle(new CustomerDeletedIE(UUID.randomUUID(), at(7, 22, 0), "aisyah"));

        assertThat(world.profiles).doesNotContainKey("aisyah");
        Reservation anonymised = world.reservations.get("res-1");
        assertThat(anonymised.anonymised()).isTrue();
        assertThat(anonymised.checkout().customer().name()).isNull();
        assertThat(anonymised.outcome().refundToCustomer()).isEqualTo(Money.ofSen(22000));
    }

    // ---- the anonymiser (Compliance list) -----------------------------------------------------------------------

    private Reservation seedCompleted() {
        world.seedReserved();
        Reservation completed = world.reservations.get("res-1").complete(at(12, 14, 0), List.of("kitchen-photo"));
        world.reservations.put("res-1", completed);
        return completed;
    }

    @Test
    @Tag("Compliance list")
    void clearsAddressAndArrivalNote12MonthsAfterProtectionWindow() {
        seedCompleted();
        AnonymiseReservations anonymiser = new AnonymiseReservations(world.reservationRepository, world.clock);

        world.now = at(13, 14, 0).atZone(com.homa.kernel.MalaysiaTime.ZONE).plusMonths(12).toInstant().minusSeconds(1);
        assertThat(anonymiser.anonymiseDue(new ReservationAnonymisationRequest()).anonymised()).isZero();
        assertThat(world.reservations.get("res-1").anonymised()).isFalse();

        world.now = at(13, 14, 0).atZone(com.homa.kernel.MalaysiaTime.ZONE).plusMonths(12).toInstant();
        assertThat(anonymiser.anonymiseDue(new ReservationAnonymisationRequest()).anonymised()).isEqualTo(1);

        Reservation anonymised = world.reservations.get("res-1");
        assertThat(anonymised.checkout().customer().address()).isNull();
        assertThat(anonymised.checkout().customer().arrivalNote()).isNull();
        assertThat(anonymised.completionMedia()).isEmpty();
        assertThat(anonymiser.anonymiseDue(new ReservationAnonymisationRequest()).anonymised()).as("once").isZero();
    }

    @Test
    @Tag("Compliance list")
    void skipsReservationsWithOpenReportOrCase() {
        Reservation completed = seedCompleted();
        world.reservations.put("res-1", completed.reportOpened());
        world.now = at(13, 14, 0).atZone(com.homa.kernel.MalaysiaTime.ZONE).plusMonths(13).toInstant();

        int anonymised = new AnonymiseReservations(world.reservationRepository, world.clock).anonymiseDue(new ReservationAnonymisationRequest()).anonymised();

        assertThat(anonymised).isZero();
        assertThat(world.reservations.get("res-1").checkout().customer().address()).isEqualTo("12 Jalan Salak, Salak Tinggi");
    }
}
