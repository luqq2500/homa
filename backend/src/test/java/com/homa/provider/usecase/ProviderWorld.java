package com.homa.provider.usecase;

import com.homa.ie.port.IntegrationEvent;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.AcceptancePolicy;
import com.homa.provider.domain.Calendar;
import com.homa.provider.domain.ExternalCalendar;
import com.homa.provider.domain.Gallery;
import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.Presets;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.Residency;
import com.homa.provider.domain.Team;
import com.homa.provider.domain.VerifiedIdentity;
import com.homa.provider.usecase.exception.ExternalCalendarUnavailable;
import com.homa.provider.usecase.port.out.CalendarRepository;
import com.homa.provider.usecase.port.out.ExternalCalendarReader;
import com.homa.provider.usecase.port.out.GalleryRepository;
import com.homa.provider.usecase.port.out.IdentityVerificationService;
import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.PayoutAccountVerifier;
import com.homa.provider.usecase.port.out.PresetCatalogue;
import com.homa.provider.usecase.port.out.ProviderIEPublisher;
import com.homa.provider.usecase.port.out.ProviderNotifier;
import com.homa.provider.usecase.port.out.ProviderOpenReservations;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** In-memory fakes of every out-port of the Provider context, and the Example setup: Kemas Home, Azman, Siti and Nurul. */
final class ProviderWorld {

    static final Instant NOW = Instant.parse("2026-12-06T04:00:00Z");
    static final LocalDate TODAY = LocalDate.of(2026, 12, 6);

    final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    final Map<String, Provider> providers = new LinkedHashMap<>();
    final Map<String, Team> teams = new HashMap<>();
    final Map<String, Offering> offerings = new HashMap<>();
    final Map<String, Calendar> calendars = new HashMap<>();
    final Map<String, Gallery> galleries = new HashMap<>();
    final Presets presets = new Presets(
            Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning"),
            Set.of("vacuum", "ladder"),
            Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya"));

    final Map<String, VerifiedIdentity> passedChecks = new HashMap<>();
    final Set<String> matchingFacePhotos = new HashSet<>();
    final List<String> identityNumbersChecked = new ArrayList<>();
    boolean payoutHolderMatches = true;
    final List<String> payoutChecks = new ArrayList<>();
    final List<String> notifications = new ArrayList<>();
    final Map<String, String> keptMedia = new LinkedHashMap<>();
    final List<String> deletedMedia = new ArrayList<>();
    int openReservations;
    List<TimeInterval> externalBusy = List.of();
    boolean externalCalendarDown;
    final List<IntegrationEvent> events = new ArrayList<>();

    final ProviderRepository providerRepository = new ProviderRepository() {
        @Override
        public Optional<Provider> findById(String providerId) {
            return Optional.ofNullable(providers.get(providerId));
        }

        @Override
        public Optional<Provider> findBySubject(String subject) {
            return providers.values().stream().filter(p -> p.subject().equals(subject)).findFirst();
        }

        @Override
        public void save(Provider provider) {
            providers.put(provider.id(), provider);
        }
    };
    final TeamRepository teamRepository = new TeamRepository() {
        @Override
        public Team of(String providerId) {
            return teams.getOrDefault(providerId, Team.empty());
        }

        @Override
        public void save(String providerId, Team team) {
            teams.put(providerId, team);
        }
    };
    final OfferingRepository offeringRepository = new OfferingRepository() {
        @Override
        public Optional<Offering> of(String providerId) {
            return Optional.ofNullable(offerings.get(providerId));
        }

        @Override
        public void save(String providerId, Offering offering) {
            offerings.put(providerId, offering);
        }
    };
    final CalendarRepository calendarRepository = new CalendarRepository() {
        @Override
        public Calendar of(String providerId) {
            return calendars.getOrDefault(providerId, Calendar.initial());
        }

        @Override
        public void save(String providerId, Calendar calendar) {
            calendars.put(providerId, calendar);
        }
    };
    final GalleryRepository galleryRepository = new GalleryRepository() {
        @Override
        public Gallery of(String providerId) {
            return galleries.getOrDefault(providerId, Gallery.empty());
        }

        @Override
        public void save(String providerId, Gallery gallery) {
            galleries.put(providerId, gallery);
        }
    };
    final PresetCatalogue presetCatalogue = () -> presets;
    final IdentityVerificationService identityService = new IdentityVerificationService() {
        @Override
        public Optional<VerifiedIdentity> passedCheck(String checkReference) {
            return Optional.ofNullable(passedChecks.get(checkReference));
        }

        @Override
        public boolean facePhotoMatches(String photoReference, String identityNumber) {
            identityNumbersChecked.add(identityNumber);
            return matchingFacePhotos.contains(photoReference);
        }
    };
    final PayoutAccountVerifier payoutAccountVerifier = (accountReference, identityNumber) -> {
        payoutChecks.add(accountReference + " for " + identityNumber);
        return payoutHolderMatches;
    };
    final ProviderNotifier notifier = new ProviderNotifier() {
        @Override
        public void payoutAccountChanged(String providerId) {
            notifications.add("payout account changed: " + providerId);
        }

        @Override
        public void calendarSyncFailed(String providerId) {
            notifications.add("calendar sync failed: " + providerId);
        }
    };
    final MediaStore mediaStore = new MediaStore() {
        @Override
        public void keep(String fileReference, String photoId) {
            keptMedia.put(photoId, fileReference);
        }

        @Override
        public void delete(String photoId) {
            deletedMedia.add(photoId);
        }

        @Override
        public String urlOf(String photoId) {
            return "https://media.homa.test/" + photoId;
        }
    };
    final ExternalCalendarReader calendarReader = calendar -> {
        if (externalCalendarDown) {
            throw new ExternalCalendarUnavailable("down");
        }
        return externalBusy;
    };
    final ProviderOpenReservations openReservationsReadModel = providerId -> openReservations;
    final ProviderIEPublisher publisher = events::add;

    final ProviderTermsPublisher terms =
            new ProviderTermsPublisher(providerRepository, teamRepository, offeringRepository, calendarRepository, publisher, clock);

    // ---- the Example setup ------------------------------------------------------------------------------------

    static VerifiedIdentity identity(String name, String number, LocalDate dateOfBirth, Residency residency) {
        return new VerifiedIdentity(name, number, dateOfBirth, residency, "face-" + name.toLowerCase(), TODAY.minusDays(2));
    }

    static VerifiedIdentity azmanIdentity() {
        return identity("Azman", "850312-14-5551", LocalDate.of(1985, 3, 12), Residency.CITIZEN);
    }

    static VerifiedIdentity sitiIdentity() {
        return identity("Siti", "970101-14-1234", LocalDate.of(1997, 1, 1), Residency.CITIZEN);
    }

    static VerifiedIdentity nurulIdentity() {
        return identity("Nurul", "000202-14-4321", LocalDate.of(2000, 2, 2), Residency.PERMANENT_RESIDENT);
    }

    /** Kemas Home: Azman's provider with a verified payout account, and no helper, offering or calendar yet. */
    Provider kemasHome() {
        Provider provider = Provider.open("kemas-home", "google|azman", Person.owner("p-azman", azmanIdentity(), TODAY))
                .changePayoutAccount("bank-1")
                .payoutAccountChecked("bank-1", true);
        providers.put(provider.id(), provider);
        return provider;
    }

    /** Siti and Nurul are active. */
    void withSitiAndNurul() {
        teams.put(
                "kemas-home",
                Team.empty()
                        .add(Person.helper("p-siti", sitiIdentity(), true, TODAY))
                        .add(Person.helper("p-nurul", nurulIdentity(), true, TODAY)));
    }

    /** RM25 per helper per hour, RM20 travel, Request; minimum helpers as given. */
    void withOffering(int minimumHelpers) {
        offerings.put(
                "kemas-home",
                Offering.choosing(presets, 2)
                        .jobs(Set.of("kitchen cleaning", "laundry folding"))
                        .cities(Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya"))
                        .hourlyRate(Money.ofSen(2500))
                        .travelFee(Money.ofSen(2000))
                        .policy(AcceptancePolicy.REQUEST)
                        .minimumHelpers(minimumHelpers)
                        .build());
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
