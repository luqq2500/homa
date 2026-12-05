package com.homa.reservation.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.AcceptancePolicy;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.CustomerSchedule;
import com.homa.reservation.domain.EndCause;
import com.homa.reservation.domain.HomaValues;
import com.homa.reservation.domain.HomeAddress;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderSchedule;
import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.domain.ProviderTermsBuilder;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.Scenes;
import com.homa.shared.persistence.ConcurrentChange;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What Reservation keeps in Postgres, and how two changes that race are told apart. */
class ReservationStoresTest {

    private static final Instant MONDAY_20_00 = Scenes.MONDAY_20_00;

    private final JdbcClient jdbc = JdbcClient.create(PostgresTestDatabase.freshMigratedSchema());
    private final JdbcCustomerProfiles profiles = new JdbcCustomerProfiles(jdbc);
    private final JdbcProviderTerms providerTerms = new JdbcProviderTerms(jdbc);
    private final JdbcProviderSchedules providerSchedules = new JdbcProviderSchedules(jdbc);
    private final JdbcCustomerSchedules customerSchedules = new JdbcCustomerSchedules(jdbc);
    private final JdbcCheckouts checkouts = new JdbcCheckouts(jdbc);
    private final JdbcReservations reservations = new JdbcReservations(jdbc);

    private Reservation aisyahsRequest() {
        Checkout checkout = Scenes.aisyahsCheckout();
        checkouts.save(checkout);
        return Reservation.request(checkout, ProviderTermsBuilder.kemasHome().build(), MONDAY_20_00);
    }

    // Read models

    @Test
    @Tag("RES-1")
    void aCustomersProfileIsFoundByTheirAccountAndByTheirId() {
        profiles.save(Scenes.aisyah());

        assertThat(profiles.findByAccount("GOOGLE:google-aisyah")).contains(Scenes.aisyah());
        assertThat(profiles.find(new CustomerId("aisyah-1"))).contains(Scenes.aisyah());
        assertThat(profiles.findByAccount("GOOGLE:nobody")).isEmpty();
        assertThat(profiles.find(new CustomerId("nobody"))).isEmpty();
    }

    @Test
    @Tag("RES-1")
    void aNewerProfileReplacesTheLastOneForTheSameCustomer() {
        profiles.save(Scenes.aisyah());
        CustomerProfile moved = new CustomerProfile(
                Scenes.aisyah().id(),
                Scenes.aisyah().account(),
                new HomeAddress("99 Jalan Baru 9", "Cyberjaya", "Red gate"),
                MONDAY_20_00.plusSeconds(60));

        profiles.save(moved);

        assertThat(profiles.find(Scenes.aisyah().id())).contains(moved);
        assertThat(jdbc.sql("SELECT count(*) FROM customer_profile").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    @Tag("RES-4")
    void aProvidersTermsComeBackAsAnnounced() {
        ProviderTerms kemasHome = ProviderTermsBuilder.kemasHome().build();

        providerTerms.save(kemasHome);

        assertThat(providerTerms.find(kemasHome.id())).contains(kemasHome);
        assertThat(providerTerms.find(new ProviderId("nobody"))).isEmpty();
    }

    @Test
    @Tag("RES-9")
    void aNewerAnnouncementReplacesTheProvidersTerms() {
        providerTerms.save(ProviderTermsBuilder.kemasHome().build());
        ProviderTerms dearer = ProviderTermsBuilder.kemasHome()
                .rate(Money.ofRinggit(30))
                .instant()
                .serving("Cyberjaya")
                .asOf(MONDAY_20_00.plusSeconds(60))
                .build();

        providerTerms.save(dearer);

        ProviderTerms found = providerTerms.find(dearer.id()).orElseThrow();
        assertThat(found).isEqualTo(dearer);
        assertThat(found.acceptancePolicy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertThat(jdbc.sql("SELECT count(*) FROM provider_terms").query(Integer.class).single()).isEqualTo(1);
    }

    // Schedules

    @Test
    @Tag("RES-10")
    void aProviderWithNoScheduleYetHasAnEmptyOne() {
        ProviderSchedule schedule = providerSchedules.load(new ProviderId("kemas-home"));

        assertThat(schedule.workingHours()).isEmpty();
        assertThat(schedule.held()).isEmpty();
        assertThat(schedule.version()).isZero();
    }

    @Test
    @Tag("RES-10")
    void aProvidersWorkingHoursBusyTimeAndHeldTimeComeBackAsSaved() {
        ProviderSchedule schedule = providerSchedules.load(new ProviderId("kemas-home"));
        schedule.updateWorkingHours(MONDAY_20_00, ProviderTermsBuilder.MONDAY_TO_SATURDAY);
        schedule.updateBusy(MONDAY_20_00, List.of(Scenes.saturday(15, 16)));
        Reservation request = aisyahsRequest();
        schedule.claim(request.id(), request.checkout().job(), Duration.ofMinutes(30));
        providerSchedules.save(schedule);

        ProviderSchedule found = providerSchedules.load(new ProviderId("kemas-home"));

        assertThat(found.workingHours()).containsExactlyElementsOf(ProviderTermsBuilder.MONDAY_TO_SATURDAY);
        assertThat(found.workingHoursAsOf()).isEqualTo(MONDAY_20_00);
        assertThat(found.busy()).containsExactly(Scenes.saturday(15, 16));
        assertThat(found.busyAsOf()).isEqualTo(MONDAY_20_00);
        assertThat(found.held()).containsEntry(request.id(), new TimeInterval(Scenes.saturdayAt(10, 0), Scenes.saturdayAt(14, 30)));
        assertThat(found.version()).isEqualTo(1);
    }

    @Test
    @Tag("RES-12")
    void everySaveOfAProvidersScheduleMovesItsVersionOn() {
        ProviderSchedule first = providerSchedules.load(new ProviderId("kemas-home"));
        first.updateBusy(MONDAY_20_00, List.of());
        providerSchedules.save(first);
        ProviderSchedule second = providerSchedules.load(new ProviderId("kemas-home"));
        second.updateBusy(MONDAY_20_00.plusSeconds(1), List.of(Scenes.saturday(9, 10)));

        providerSchedules.save(second);

        assertThat(providerSchedules.load(new ProviderId("kemas-home")).version()).isEqualTo(2);
    }

    @Test
    @Tag("RES-12")
    void whenTwoPaymentsClaimTheSameProvidersTimeTheSecondSaveFindsTheFirstWasRecorded() {
        ProviderSchedule aisyahsView = providerSchedules.load(new ProviderId("kemas-home"));
        ProviderSchedule meisView = providerSchedules.load(new ProviderId("kemas-home"));
        aisyahsView.updateBusy(MONDAY_20_00, List.of());
        meisView.updateBusy(MONDAY_20_00, List.of());

        providerSchedules.save(aisyahsView);

        assertThatThrownBy(() -> providerSchedules.save(meisView)).isInstanceOf(ConcurrentChange.class);
        assertThatThrownBy(() -> providerSchedules.save(aisyahsView)).isInstanceOf(ConcurrentChange.class);
    }

    @Test
    @Tag("RES-11")
    void aCustomerWithNoScheduleYetHasAnEmptyOne() {
        CustomerSchedule schedule = customerSchedules.load(Scenes.aisyah().id());

        assertThat(schedule.held()).isEmpty();
        assertThat(schedule.version()).isZero();
    }

    @Test
    @Tag("RES-11")
    void aCustomersHeldTimeComesBackAsSavedAndAStaleSaveIsTurnedAway() {
        CustomerSchedule schedule = customerSchedules.load(Scenes.aisyah().id());
        CustomerSchedule other = customerSchedules.load(Scenes.aisyah().id());
        Reservation request = aisyahsRequest();
        schedule.claim(request.id(), request.checkout().job());
        customerSchedules.save(schedule);

        CustomerSchedule found = customerSchedules.load(Scenes.aisyah().id());
        assertThat(found.held()).containsEntry(request.id(), Scenes.saturday(10, 14));
        assertThat(found.version()).isEqualTo(1);

        found.release(request.id());
        customerSchedules.save(found);
        assertThat(customerSchedules.load(Scenes.aisyah().id()).held()).isEmpty();
        assertThatThrownBy(() -> customerSchedules.save(other)).isInstanceOf(ConcurrentChange.class);
    }

    // Checkouts and reservations

    @Test
    @Tag("RES-9")
    void aCheckoutComesBackWithTheTermsAndTheAddressItWasPricedAt() {
        Checkout checkout = Scenes.aisyahsCheckout();

        checkouts.save(checkout);
        checkouts.save(checkout);

        Checkout found = checkouts.find(checkout.id()).orElseThrow();
        assertThat(found.id()).isEqualTo(checkout.id());
        assertThat(found.customerId()).isEqualTo(Scenes.aisyah().id());
        assertThat(found.providerId()).isEqualTo(new ProviderId("kemas-home"));
        assertThat(found.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
        assertThat(found.job()).isEqualTo(Scenes.saturday(10, 14));
        assertThat(found.address()).isEqualTo(Scenes.aisyah().address());
        assertThat(found.terms()).isEqualTo(checkout.terms());
        assertThat(found.total()).isEqualTo(Money.ofRinggit(220));
        assertThat(found.startedAt()).isEqualTo(MONDAY_20_00);
        assertThat(jdbc.sql("SELECT count(*) FROM checkout").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    @Tag("RES-9")
    void aCheckoutThatWasNeverStartedIsNotFound() {
        assertThat(checkouts.find(Scenes.aisyahsCheckout().id())).isEmpty();
    }

    @Test
    @Tag("RES-8")
    void everyRepositoryRoundTripsItsAggregate() {
        Reservation request = aisyahsRequest();

        reservations.save(request);

        Reservation found = reservations.find(request.id()).orElseThrow();
        assertThat(found.status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(found.requestedAt()).isEqualTo(MONDAY_20_00);
        assertThat(found.acceptanceDeadline()).contains(MONDAY_20_00.plus(Duration.ofHours(24)));
        assertThat(found.endedAt()).isEmpty();
        assertThat(found.checkout().terms()).isEqualTo(request.checkout().terms());
        assertThat(found.total()).isEqualTo(Money.ofRinggit(220));
        assertThat(found.version()).isEqualTo(1);
    }

    @Test
    @Tag("RES-14")
    void aReservationAtAnInstantProviderHasNoDeadline() {
        ProviderTerms instantKemasHome = ProviderTermsBuilder.kemasHome().instant().build();
        Checkout checkout = Scenes.checkout(Scenes.aisyah(), instantKemasHome, 10, 4, 2);
        checkouts.save(checkout);
        Reservation reserved = Reservation.request(checkout, instantKemasHome, MONDAY_20_00);

        reservations.save(reserved);

        Reservation found = reservations.find(checkout.id()).orElseThrow();
        assertThat(found.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(found.acceptanceDeadline()).isEmpty();
    }

    @Test
    @Tag("RES-15")
    void anAcceptanceIsSavedAndMovesTheVersionOn() {
        Reservation request = aisyahsRequest();
        reservations.save(request);
        Reservation loaded = reservations.find(request.id()).orElseThrow();
        loaded.accept(MONDAY_20_00.plusSeconds(60));

        reservations.save(loaded);

        Reservation found = reservations.find(request.id()).orElseThrow();
        assertThat(found.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(found.version()).isEqualTo(2);
    }

    @Test
    @Tag("CHANGE-3")
    void whenTheProviderAcceptsAndTheCustomerWithdrawsTogetherOnlyTheFirstOneRecordedIsKept() {
        Reservation request = aisyahsRequest();
        reservations.save(request);
        Reservation azmansView = reservations.find(request.id()).orElseThrow();
        Reservation aisyahsView = reservations.find(request.id()).orElseThrow();
        azmansView.accept(MONDAY_20_00.plusSeconds(60));
        aisyahsView.withdraw(MONDAY_20_00.plusSeconds(61));

        reservations.save(azmansView);

        assertThatThrownBy(() -> reservations.save(aisyahsView)).isInstanceOf(ConcurrentChange.class);
        assertThat(reservations.find(request.id()).orElseThrow().status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    @Tag("RES-8")
    void aReservationSavedTwiceAsNewIsTheSecondOnesLoss() {
        Reservation request = aisyahsRequest();
        reservations.save(request);

        assertThatThrownBy(() -> reservations.save(request)).isInstanceOf(ConcurrentChange.class);
    }

    @Test
    @Tag("RES-17")
    void onlyRequestsThatReachedTheirDeadlineAreFoundToExpire() {
        Reservation request = aisyahsRequest();
        reservations.save(request);
        Instant deadline = request.acceptanceDeadline().orElseThrow();

        assertThat(reservations.findRequestedWithDeadlineReachedBy(deadline.minusSeconds(1))).isEmpty();
        assertThat(reservations.findRequestedWithDeadlineReachedBy(deadline))
                .extracting(Reservation::id)
                .containsExactly(request.id());
    }

    @Test
    @Tag("RES-17")
    void aReservationThatWasAcceptedOrEndedIsNeverFoundToExpire() {
        Reservation request = aisyahsRequest();
        reservations.save(request);
        Reservation accepted = reservations.find(request.id()).orElseThrow();
        accepted.accept(MONDAY_20_00.plusSeconds(60));
        reservations.save(accepted);

        assertThat(reservations.findRequestedWithDeadlineReachedBy(MONDAY_20_00.plus(Duration.ofDays(3)))).isEmpty();
    }

    private Reservation reservedForSaturday() {
        ProviderTerms instantKemasHome = ProviderTermsBuilder.kemasHome().instant().build();
        Checkout checkout = Scenes.checkout(Scenes.aisyah(), instantKemasHome, 10, 4, 2);
        checkouts.save(checkout);
        Reservation reserved = Reservation.request(checkout, instantKemasHome, MONDAY_20_00);
        reservations.save(reserved);
        return reserved;
    }

    @Test
    @Tag("HANDLE-3")
    void aCompletedReservationComesBackWithItsAfterPhotosAndTheTimeItEnded() {
        Reservation reserved = reservedForSaturday();
        Reservation loaded = reservations.find(reserved.id()).orElseThrow();
        Instant afterTheJob = loaded.checkout().job().end().plusSeconds(60);
        loaded.complete(afterTheJob, List.of("photos/kitchen.jpg", "photos/laundry.jpg"));

        reservations.save(loaded);

        Reservation found = reservations.find(reserved.id()).orElseThrow();
        assertThat(found.status()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(found.afterPhotos()).containsExactly("photos/kitchen.jpg", "photos/laundry.jpg");
        assertThat(found.endedAt()).contains(afterTheJob);
        assertThat(found.version()).isEqualTo(2);
    }

    @Test
    @Tag("HANDLE-4")
    void theRemindersAlreadySentComeBackAsTheyWere() {
        Reservation reserved = reservedForSaturday();
        Reservation loaded = reservations.find(reserved.id()).orElseThrow();
        loaded.completionReminderSent(loaded.checkout().job().end());

        reservations.save(loaded);

        assertThat(reservations.find(reserved.id()).orElseThrow().remindersSent()).isEqualTo(1);
    }

    @Test
    @Tag("HANDLE-4")
    void theHomaValuesAReservationWasMadeWithComeBackWithItsCheckout() {
        Reservation reserved = reservedForSaturday();

        HomaValues homa = reservations.find(reserved.id()).orElseThrow().checkout().terms().homa();

        assertThat(homa).isEqualTo(HomaValues.current());
        assertThat(homa.completionReminders()).containsExactly(Duration.ZERO, Duration.ofHours(2));
        assertThat(homa.protectionWindowExtension()).isEqualTo(Duration.ofHours(24));
    }

    @Test
    @Tag("HANDLE-4")
    void onlyReservedJobsThatEndedWithRemindersLeftAreFoundOverdueForCompletion() {
        Reservation reserved = reservedForSaturday();
        Instant jobEnd = reserved.checkout().job().end();

        assertThat(reservations.findOverdueForCompletion(jobEnd.minusSeconds(1))).isEmpty();
        assertThat(reservations.findOverdueForCompletion(jobEnd))
                .extracting(Reservation::id)
                .containsExactly(reserved.id());
    }

    @Test
    @Tag("HANDLE-4")
    void aReservationWhoseRemindersWereAllSentOrWhichWasCompletedIsNotOverdue() {
        Reservation reserved = reservedForSaturday();
        Instant jobEnd = reserved.checkout().job().end();
        Reservation loaded = reservations.find(reserved.id()).orElseThrow();
        loaded.completionReminderSent(jobEnd.plus(Duration.ofHours(3)));
        reservations.save(loaded);

        assertThat(reservations.findOverdueForCompletion(jobEnd.plus(Duration.ofDays(1)))).isEmpty();
    }

    @Test
    @Tag("HANDLE-4")
    void aReservationRemindedAtTheJobEndIsOverdueAgainOnlyTwoHoursLater() {
        Reservation reserved = reservedForSaturday();
        Instant jobEnd = reserved.checkout().job().end();
        Reservation loaded = reservations.find(reserved.id()).orElseThrow();
        loaded.completionReminderSent(jobEnd);
        reservations.save(loaded);

        assertThat(reservations.findOverdueForCompletion(jobEnd.plus(Duration.ofMinutes(119)))).isEmpty();
        assertThat(reservations.findOverdueForCompletion(jobEnd.plus(Duration.ofHours(2))))
                .extracting(Reservation::id)
                .containsExactly(reserved.id());
    }

    @Test
    @Tag("CHANGE-5")
    void aReservationCancelledByItsCustomerComesBackWithWhoCancelledIt() {
        Reservation reserved = reservedForSaturday();
        Reservation loaded = reservations.find(reserved.id()).orElseThrow();
        Instant fridayNight = loaded.checkout().job().start().minus(Duration.ofHours(12));
        loaded.cancelByCustomer(fridayNight);

        reservations.save(loaded);

        Reservation found = reservations.find(reserved.id()).orElseThrow();
        assertThat(found.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(found.endCause()).contains(EndCause.CUSTOMER_CANCELLED);
        assertThat(found.endedAt()).contains(fridayNight);
        assertThat(found.version()).isEqualTo(2);
    }

    @Test
    @Tag("HANDLE-2")
    void aReservationCancelledByItsProviderComesBackWithWhoCancelledIt() {
        Reservation reserved = reservedForSaturday();
        Reservation loaded = reservations.find(reserved.id()).orElseThrow();
        loaded.cancelByProvider(MONDAY_20_00.plusSeconds(60));

        reservations.save(loaded);

        Reservation found = reservations.find(reserved.id()).orElseThrow();
        assertThat(found.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(found.endCause()).contains(EndCause.PROVIDER_CANCELLED);
    }

    @Test
    @Tag("CHANGE-4")
    void aReservationThatWasNotCancelledHasNoCauseAndTheCutOffItWasMadeWithComesBack() {
        Reservation reserved = reservedForSaturday();

        Reservation found = reservations.find(reserved.id()).orElseThrow();

        assertThat(found.endCause()).isEmpty();
        assertThat(found.checkout().terms().homa().freeCancellationCutoff()).isEqualTo(Duration.ofHours(24));
        assertThat(found.checkout().terms().homa()).isEqualTo(HomaValues.current());
    }

    @Test
    @Tag("CHANGE-3")
    void whenTheProviderCancelsAndTheCustomerCancelsTogetherOnlyTheFirstOneRecordedIsKept() {
        Reservation reserved = reservedForSaturday();
        Reservation azmansView = reservations.find(reserved.id()).orElseThrow();
        Reservation aisyahsView = reservations.find(reserved.id()).orElseThrow();
        azmansView.cancelByProvider(MONDAY_20_00.plusSeconds(60));
        aisyahsView.cancelByCustomer(MONDAY_20_00.plusSeconds(61));

        reservations.save(azmansView);

        assertThatThrownBy(() -> reservations.save(aisyahsView)).isInstanceOf(ConcurrentChange.class);
        assertThat(reservations.find(reserved.id()).orElseThrow().endCause()).contains(EndCause.PROVIDER_CANCELLED);
    }

    @Test
    @Tag("HANDLE-3")
    void aCompletedReservationIsNotOverdueForCompletion() {
        Reservation reserved = reservedForSaturday();
        Instant jobEnd = reserved.checkout().job().end();
        Reservation loaded = reservations.find(reserved.id()).orElseThrow();
        loaded.complete(jobEnd, List.of("photos/kitchen.jpg"));
        reservations.save(loaded);

        assertThat(reservations.findOverdueForCompletion(jobEnd.plus(Duration.ofDays(1)))).isEmpty();
    }

    @Test
    @Tag("HANDLE-4")
    void aRequestThatWasNeverAcceptedIsNotOverdueForCompletion() {
        Reservation request = aisyahsRequest();
        reservations.save(request);

        assertThat(reservations.findOverdueForCompletion(request.checkout().job().end().plus(Duration.ofDays(1))))
                .isEmpty();
    }

    @Test
    @Tag("RES-8")
    void aReservationThatWasNeverMadeIsNotFound() {
        assertThat(reservations.find(Scenes.aisyahsCheckout().id())).isEmpty();
    }

    // Retention

    private Reservation completedForAisyah() {
        Reservation reservation = aisyahsRequest();
        reservation.accept(MONDAY_20_00.plus(Duration.ofHours(2)));
        reservation.complete(Scenes.saturdayAt(14, 0), List.of("photos/kitchen-after"));
        reservations.save(reservation);
        return reservations.find(reservation.id()).orElseThrow();
    }

    @Test
    void anAnonymisedReservationKeepsItsCityAndLosesItsAddressArrivalNoteAndPhotos() {
        Reservation reservation = completedForAisyah();
        reservation.anonymise(reservation.personalDataExpiresAt(), false);

        reservations.save(reservation);

        Reservation stored = reservations.find(reservation.id()).orElseThrow();
        assertThat(stored.isAnonymised()).isTrue();
        assertThat(stored.checkout().address().city()).isEqualTo(Scenes.aisyah().address().city());
        assertThat(stored.afterPhotos()).isEmpty();
        assertThat(stored.total()).isEqualTo(reservation.total());
    }

    @Test
    void theReservationsHoldingAnAddressAreFoundByWhenTheirJobEnded() {
        Reservation reservation = completedForAisyah();
        Instant jobEnd = reservation.checkout().job().end();

        assertThat(reservations.findHoldingAddressWithJobEndedBy(jobEnd.minusSeconds(1))).isEmpty();
        assertThat(reservations.findHoldingAddressWithJobEndedBy(jobEnd)).hasSize(1);

        reservation.anonymise(reservation.personalDataExpiresAt(), false);
        reservations.save(reservation);

        assertThat(reservations.findHoldingAddressWithJobEndedBy(jobEnd)).isEmpty();
    }

    @Test
    void theReservationsOfACustomerAreFoundByCustomerEvenOnceTheirAddressWasRemoved() {
        Reservation reservation = completedForAisyah();

        assertThat(reservations.findOfCustomer(Scenes.aisyah().id())).hasSize(1);
        assertThat(reservations.findOfCustomer(Scenes.mei().id())).isEmpty();

        reservation.anonymiseForDeletedCustomer();
        reservations.save(reservation);

        assertThat(reservations.findOfCustomer(Scenes.aisyah().id()))
                .singleElement()
                .satisfies(found -> assertThat(found.isAnonymised()).isTrue());
    }

    @Test
    void aDeletedCustomersProfileIsForgotten() {
        profiles.save(Scenes.aisyah());

        profiles.delete(Scenes.aisyah().id());

        assertThat(profiles.find(Scenes.aisyah().id())).isEmpty();
    }

    @Test
    void anOpenReportIsRememberedUntilItIsResolved() {
        JdbcOpenReports openReports = new JdbcOpenReports(jdbc);
        com.homa.reservation.domain.ReservationId reservation = Scenes.aisyahsCheckout().id();

        openReports.opened("report-1", reservation);
        openReports.opened("report-1", reservation);
        assertThat(openReports.anyOpenAbout(reservation)).isTrue();

        openReports.resolved("report-1");
        assertThat(openReports.anyOpenAbout(reservation)).isFalse();
    }
}
