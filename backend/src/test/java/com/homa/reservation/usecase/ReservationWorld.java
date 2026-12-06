package com.homa.reservation.usecase;

import static com.homa.reservation.domain.ReservationFixtures.at;

import com.homa.ie.port.IntegrationEvent;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.CustomerSchedule;
import com.homa.reservation.domain.ProviderCapacity;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationFixtures;
import com.homa.reservation.usecase.port.out.CheckoutRepository;
import com.homa.reservation.usecase.port.out.CustomerProfiles;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.LiveMediaStore;
import com.homa.reservation.usecase.port.out.ProviderCapacityRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** In-memory fakes of every out-port of the Reservation context, a clock the test can move, and the Example setup. */
public final class ReservationWorld {

    /** Monday 22:00 Malaysian time, when Azman accepts. */
    public Instant now = at(7, 22, 0);

    final Clock clock = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    final Map<String, Checkout> checkouts = new LinkedHashMap<>();
    final Map<String, Reservation> reservations = new LinkedHashMap<>();
    final Map<String, ProviderCapacity> capacities = new LinkedHashMap<>();
    final Map<String, CustomerSchedule> schedules = new LinkedHashMap<>();
    final Map<String, CustomerProfile> profiles = new LinkedHashMap<>();
    final Set<String> liveMedia = new java.util.HashSet<>();
    final List<String> notices = new ArrayList<>();
    final List<IntegrationEvent> events = new ArrayList<>();

    final CheckoutRepository checkoutRepository = new CheckoutRepository() {
        @Override
        public void save(Checkout checkout) {
            checkouts.put(checkout.id(), checkout);
        }

        @Override
        public Optional<Checkout> find(String checkoutId) {
            return Optional.ofNullable(checkouts.get(checkoutId));
        }
    };

    final ReservationRepository reservationRepository = new ReservationRepository() {
        @Override
        public void save(Reservation reservation) {
            reservations.put(reservation.id(), reservation);
        }

        @Override
        public Optional<Reservation> find(String reservationId) {
            return Optional.ofNullable(reservations.get(reservationId));
        }

        @Override
        public List<Reservation> ofCustomer(String customerId) {
            return reservations.values().stream().filter(r -> r.checkout().customer().customerId().equals(customerId)).toList();
        }

        @Override
        public List<Reservation> requestedOfProvider(String providerId) {
            return reservations.values().stream()
                    .filter(r -> r.checkout().terms().providerId().equals(providerId) && r.status() == Reservation.Status.REQUESTED)
                    .toList();
        }

        @Override
        public List<Reservation> openOfProvider(String providerId) {
            return reservations.values().stream().filter(r -> r.checkout().terms().providerId().equals(providerId) && r.isOpen()).toList();
        }

        @Override
        public List<Reservation> openOfCustomer(String customerId) {
            return reservations.values().stream().filter(r -> r.checkout().customer().customerId().equals(customerId) && r.isOpen()).toList();
        }

        @Override
        public List<Reservation> requestsDueBy(Instant moment) {
            return reservations.values().stream()
                    .filter(r -> r.status() == Reservation.Status.REQUESTED && !r.acceptanceDeadline().isAfter(moment))
                    .toList();
        }

        @Override
        public List<Reservation> reservedWhoseJobEndedBy(Instant moment) {
            return reservations.values().stream()
                    .filter(r -> r.status() == Reservation.Status.RESERVED && !r.jobTime().end().isAfter(moment))
                    .toList();
        }

        @Override
        public List<Reservation> endedWithProtectionWindowOverBy(Instant moment) {
            return reservations.values().stream()
                    .filter(r -> !r.isOpen() && !r.anonymised() && !r.protectionWindow().end().isAfter(moment))
                    .toList();
        }
    };

    final ProviderCapacityRepository capacityRepository = new ProviderCapacityRepository() {
        @Override
        public Optional<ProviderCapacity> find(String providerId) {
            return Optional.ofNullable(capacities.get(providerId));
        }

        @Override
        public List<ProviderCapacity> all() {
            return List.copyOf(capacities.values());
        }

        @Override
        public void save(ProviderCapacity capacity) {
            capacities.put(capacity.terms().providerId(), capacity);
        }
    };

    final CustomerScheduleRepository scheduleRepository = new CustomerScheduleRepository() {
        @Override
        public CustomerSchedule of(String customerId) {
            return schedules.getOrDefault(customerId, CustomerSchedule.of(customerId));
        }

        @Override
        public void save(CustomerSchedule schedule) {
            schedules.put(schedule.customerId(), schedule);
        }
    };

    final CustomerProfiles profileRepository = new CustomerProfiles() {
        @Override
        public Optional<CustomerProfile> find(String customerId) {
            return Optional.ofNullable(profiles.get(customerId));
        }

        @Override
        public void save(CustomerProfile profile) {
            profiles.put(profile.customerId(), profile);
        }

        @Override
        public void delete(String customerId) {
            profiles.remove(customerId);
        }
    };

    final LiveMediaStore liveMediaStore = ids -> liveMedia.containsAll(ids);

    final ReservationNotifier notifier = new ReservationNotifier() {
        @Override
        public void providerToldOfRequest(Reservation r) {
            notices.add("provider told of request " + r.id());
        }

        @Override
        public void customerToldReserved(Reservation r) {
            notices.add("customer told reserved " + r.id());
        }

        @Override
        public void customerToldDeclinedOrExpired(Reservation r) {
            notices.add("customer told " + r.status() + " " + r.id());
        }

        @Override
        public void customerToldPaymentRefunded(String checkoutId, String customerId) {
            notices.add("customer told payment refunded " + checkoutId);
        }

        @Override
        public void providerToldCustomerEnded(Reservation r) {
            notices.add("provider told " + r.status() + " " + r.id());
        }

        @Override
        public void customerToldProviderCancelled(Reservation r) {
            notices.add("customer told provider cancelled " + r.id());
        }

        @Override
        public void customerToldCompleted(Reservation r) {
            notices.add("customer told completed " + r.id() + " " + r.completionMedia());
        }

        @Override
        public void providerReminded(Reservation r) {
            notices.add("provider reminded " + r.id());
        }

        @Override
        public void bothToldReportOutcome(Reservation r) {
            notices.add("both told report outcome " + r.id());
        }

        @Override
        public void bothToldSuspension(Reservation r) {
            notices.add("both told suspension " + r.id());
        }
    };

    final ReservationIEPublisher publisher = events::add;

    final ReservationEnder ender = new ReservationEnder(reservationRepository, capacityRepository, scheduleRepository, publisher, clock);

    // ---- the Example setup ------------------------------------------------------------------------------------

    /** Kemas Home is known with Siti and Nurul, and Aisyah has registered and verified her phone. */
    public ReservationWorld() {
        capacities.put("kemas-home", ProviderCapacity.of(ReservationFixtures.kemasHome()));
        profiles.put("aisyah", new CustomerProfile("aisyah", "Aisyah", "12 Jalan Salak, Salak Tinggi", "Salak Tinggi", "Guardhouse: say unit B-12-3", true));
    }

    /** Aisyah's standard reservation, Requested at Monday 20:00, holding both helpers. */
    Reservation seedRequested() {
        Reservation reservation = ReservationFixtures.requested();
        return seed(reservation);
    }

    /** Accepted at Monday 22:00. */
    Reservation seedReserved() {
        return seed(ReservationFixtures.reserved());
    }

    Reservation seed(Reservation reservation) {
        checkouts.put(reservation.id(), reservation.checkout());
        reservations.put(reservation.id(), reservation);
        String providerId = reservation.checkout().terms().providerId();
        capacities.put(providerId, capacities.get(providerId).claim(reservation.id(), reservation.checkout().helpers(), reservation.jobTime()));
        String customerId = reservation.checkout().customer().customerId();
        schedules.put(customerId, scheduleRepository.of(customerId).add(reservation.id(), reservation.jobTime()));
        return reservation;
    }

    <T extends IntegrationEvent> List<T> published(Class<T> type) {
        return events.stream().filter(type::isInstance).map(type::cast).toList();
    }

    <T extends IntegrationEvent> T onlyPublished(Class<T> type) {
        List<T> found = published(type);
        if (found.size() != 1) {
            throw new AssertionError("Expected one " + type.getSimpleName() + " but found " + found.size() + ": " + events);
        }
        return found.get(0);
    }
}
