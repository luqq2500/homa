package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.AcceptancePolicy;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.domain.WorkingDay;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReadModelHandlersTest {

    private final ReservationWorld world = new ReservationWorld();
    private final ProviderId newProvider = new ProviderId("sihat-home");

    private ProviderTermsChangedIE termsAnnouncedAt(Instant at, boolean reservable, Money rate) {
        return new ProviderTermsChangedIE(
                UUID.randomUUID().toString(),
                at,
                "sihat-home",
                "GOOGLE:google-farah",
                reservable,
                Set.of("kitchen cleaning"),
                Set.of("mop"),
                Set.of("Cyberjaya"),
                rate,
                Money.ofRinggit(15),
                "INSTANT",
                90,
                45,
                2,
                120,
                List.of(new ProviderTermsChangedIE.WorkingDay("SATURDAY", "09:00", "17:00")),
                3);
    }

    @Test
    @Tag("RES-4")
    void whatAProviderAnnouncesIsWhatCheckoutsAreCheckedAgainst() {
        world.providerTermsChanged.handle(termsAnnouncedAt(world.clock.instant(), true, Money.ofRinggit(25)));

        ProviderTerms terms = world.providerTerms.find(newProvider).orElseThrow();
        assertThat(terms.providerAccount()).isEqualTo("GOOGLE:google-farah");
        assertThat(terms.reservable()).isTrue();
        assertThat(terms.jobs()).containsExactly("kitchen cleaning");
        assertThat(terms.cities()).containsExactly("Cyberjaya");
        assertThat(terms.hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThat(terms.travelFee()).isEqualTo(Money.ofRinggit(15));
        assertThat(terms.acceptancePolicy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertThat(terms.minimumNotice()).isEqualTo(Duration.ofMinutes(90));
        assertThat(terms.buffer()).isEqualTo(Duration.ofMinutes(45));
        assertThat(terms.minimumHelpers()).isEqualTo(2);
        assertThat(terms.minimumDuration()).isEqualTo(Duration.ofHours(2));
        assertThat(terms.activeHelpers()).isEqualTo(3);
        assertThat(terms.asOf()).isEqualTo(world.clock.instant());
    }

    @Test
    @Tag("RES-4")
    void theAnnouncedWorkingHoursAreTheHoursTheProviderCanBeReserved() {
        world.providerTermsChanged.handle(termsAnnouncedAt(world.clock.instant(), true, Money.ofRinggit(25)));

        assertThat(world.providerSchedules.load(newProvider).workingHours())
                .containsExactly(new WorkingDay(DayOfWeek.SATURDAY, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        assertThat(world.providerSchedules.load(newProvider).workingHoursAsOf()).isEqualTo(world.clock.instant());
    }

    @Test
    @Tag("RES-9")
    void anAnnouncementOlderThanTheOneInUseIsIgnored() {
        Instant earlier = world.clock.instant().minusSeconds(60);
        world.providerTermsChanged.handle(termsAnnouncedAt(world.clock.instant(), true, Money.ofRinggit(30)));

        world.providerTermsChanged.handle(termsAnnouncedAt(earlier, false, Money.ofRinggit(25)));

        ProviderTerms terms = world.providerTerms.find(newProvider).orElseThrow();
        assertThat(terms.hourlyRate()).isEqualTo(Money.ofRinggit(30));
        assertThat(terms.reservable()).isTrue();
    }

    @Test
    @Tag("RES-9")
    void aNewerAnnouncementReplacesTheTermsAndASimultaneousOneToo() {
        Instant now = world.clock.instant();
        world.providerTermsChanged.handle(termsAnnouncedAt(now, true, Money.ofRinggit(25)));

        world.providerTermsChanged.handle(termsAnnouncedAt(now, true, Money.ofRinggit(28)));
        assertThat(world.providerTerms.find(newProvider).orElseThrow().hourlyRate()).isEqualTo(Money.ofRinggit(28));

        world.providerTermsChanged.handle(termsAnnouncedAt(now.plusSeconds(60), false, Money.ofRinggit(30)));
        assertThat(world.providerTerms.find(newProvider).orElseThrow().hourlyRate()).isEqualTo(Money.ofRinggit(30));
        assertThat(world.providerTerms.find(newProvider).orElseThrow().reservable()).isFalse();
    }

    @Test
    @Tag("RES-10")
    void theHoursAreChangedWithoutLosingTheTimeAReservationHolds() {
        String reservationId = world.theCustomerPays();

        world.providerTermsChanged.handle(new ProviderTermsChangedIE(
                UUID.randomUUID().toString(),
                world.clock.instant().plusSeconds(60),
                "kemas-home",
                "GOOGLE:google-azman",
                true,
                Set.of("kitchen cleaning"),
                Set.of(),
                Set.of("Salak Tinggi"),
                Money.ofRinggit(25),
                Money.ofRinggit(20),
                "REQUEST",
                120,
                30,
                1,
                60,
                List.of(new ProviderTermsChangedIE.WorkingDay("SUNDAY", "08:00", "12:00")),
                2));

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).workingHours())
                .containsExactly(new WorkingDay(DayOfWeek.SUNDAY, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).hasSize(1);
        assertThat(world.reservation(reservationId).status()).isNotNull();
    }

    @Test
    @Tag("RES-4")
    void theBusyTimeFromTheCalendarsReplacesTheLastAndIsKeptApartFromReservations() {
        String reservationId = world.theCustomerPays();
        Instant now = world.clock.instant();
        TimeInterval busy = Scenes.saturday(15, 16);

        world.calendarSynced.handle(
                new ProviderCalendarSyncedIE(UUID.randomUUID().toString(), now, "kemas-home", List.of(busy)));

        var schedule = world.providerSchedules.load(ReservationWorld.KEMAS_HOME);
        assertThat(schedule.busy()).containsExactly(busy);
        assertThat(schedule.busyAsOf()).isEqualTo(now);
        assertThat(schedule.held()).containsKey(world.reservation(reservationId).id());
    }

    @Test
    @Tag("RES-4")
    void aCalendarSyncOlderThanTheOneInUseIsIgnored() {
        Instant now = world.clock.instant();
        world.calendarSynced.handle(new ProviderCalendarSyncedIE(
                UUID.randomUUID().toString(), now, "kemas-home", List.of(Scenes.saturday(15, 16))));

        world.calendarSynced.handle(new ProviderCalendarSyncedIE(
                UUID.randomUUID().toString(), now.minusSeconds(60), "kemas-home", List.of()));

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).busy())
                .containsExactly(Scenes.saturday(15, 16));
    }

    @Test
    @Tag("RES-1")
    void aCustomersProfileIsKeptAsTheCustomerContextAnnouncedIt() {
        world.customerProfileChanged.handle(new CustomerProfileChangedIE(
                UUID.randomUUID().toString(),
                world.clock.instant(),
                "farid-1",
                "GOOGLE:google-farid",
                "5 Jalan Bunga 1",
                "Cyberjaya",
                "Second floor"));

        var profile = world.customerProfiles.findByAccount("GOOGLE:google-farid").orElseThrow();
        assertThat(profile.id()).isEqualTo(new CustomerId("farid-1"));
        assertThat(profile.address().address()).isEqualTo("5 Jalan Bunga 1");
        assertThat(profile.address().city()).isEqualTo("Cyberjaya");
        assertThat(profile.address().arrivalNote()).isEqualTo("Second floor");
        assertThat(profile.asOf()).isEqualTo(world.clock.instant());
    }

    @Test
    @Tag("RES-9")
    void aNewerProfileReplacesTheAddressButNotWhatAnExistingReservationKept() {
        String reservationId = world.theCustomerPays();

        world.customerProfileChanged.handle(new CustomerProfileChangedIE(
                UUID.randomUUID().toString(),
                world.clock.instant().plusSeconds(60),
                Scenes.aisyah().id().value(),
                Scenes.aisyah().account(),
                "99 Jalan Baru 9",
                "Cyberjaya",
                "Red gate"));

        assertThat(world.customerProfiles.findByAccount(ReservationWorld.AISYAH).orElseThrow().address().city())
                .isEqualTo("Cyberjaya");
        assertThat(world.reservation(reservationId).checkout().address().address()).isEqualTo("12 Jalan Salak 3");
    }

    @Test
    @Tag("RES-9")
    void aProfileOlderThanTheOneInUseIsIgnored() {
        world.customerProfileChanged.handle(new CustomerProfileChangedIE(
                UUID.randomUUID().toString(),
                world.clock.instant().minusSeconds(60),
                Scenes.aisyah().id().value(),
                Scenes.aisyah().account(),
                "99 Jalan Lama 9",
                "Putrajaya",
                "Old note"));

        assertThat(world.customerProfiles.findByAccount(ReservationWorld.AISYAH).orElseThrow().address().city())
                .isEqualTo("Salak Tinggi");
    }
}
