package com.homa.provider.usecase;

import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.Presets;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.dto.AddHelperRequest;
import com.homa.provider.usecase.dto.ChangePayoutAccountRequest;
import com.homa.provider.usecase.dto.EditOfferingRequest;
import com.homa.provider.usecase.dto.OnboardProviderRequest;
import com.homa.provider.usecase.dto.OnboardProviderResponse;
import com.homa.provider.usecase.port.in.CalendarConnector;
import com.homa.provider.usecase.port.in.HelperAdder;
import com.homa.provider.usecase.port.in.HelperDeactivator;
import com.homa.provider.usecase.port.in.HelperReactivator;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.in.IdentityNumberRevealer;
import com.homa.provider.usecase.port.in.OfferingEditor;
import com.homa.provider.usecase.ie.HandleProviderSuspendedIE;
import com.homa.provider.usecase.ie.HandleProviderSuspensionLiftedIE;
import com.homa.provider.usecase.ie.HandleReservationCompletedIE;
import com.homa.provider.usecase.ie.HandleReservationEndedIE;
import com.homa.provider.usecase.ie.HandleReservationRequestedIE;
import com.homa.provider.usecase.port.in.ProviderCloser;
import com.homa.provider.usecase.port.in.ProviderHelperJoiner;
import com.homa.provider.usecase.port.in.PayoutAccountChanger;
import com.homa.provider.usecase.port.in.ProfilePhotoReplacer;
import com.homa.provider.usecase.port.in.ProfilePhotoUploader;
import com.homa.provider.usecase.port.in.ProviderCalendarSyncer;
import com.homa.provider.usecase.port.in.ProviderFinder;
import com.homa.provider.usecase.port.in.ProviderOnboarder;
import com.homa.provider.usecase.port.in.ProviderPageViewer;
import com.homa.provider.usecase.port.in.WorkingHoursSetter;
import com.homa.testsupport.SettableClock;
import java.time.Duration;
import java.util.Set;

/**
 * Homa's provider context with every port faked in memory, and the people of the example setup: Azman owns Kemas
 * Home and signs in with Google; Siti and Nurul are his helpers.
 */
final class ProviderWorld {

    static final String GOOGLE = "GOOGLE";
    static final String AZMAN = "google-azman";

    final SettableClock clock = SettableClock.atStart();
    final InMemoryProviders providers = new InMemoryProviders();
    final InMemoryPersons persons = new InMemoryPersons();
    final InMemoryOfferings offerings = new InMemoryOfferings();
    final InMemoryCalendars calendars = new InMemoryCalendars();
    final InMemoryOpenReservations openReservations = new InMemoryOpenReservations();
    final FakeIdentityVerification verification = new FakeIdentityVerification();
    final FakePayoutVerifier payoutVerifier = new FakePayoutVerifier();
    final FakeCalendarReader calendarReader = new FakeCalendarReader();
    final RecordingNotifier notifier = new RecordingNotifier();
    final RecordingPublisher events = new RecordingPublisher();
    final InMemoryMediaStore media = new InMemoryMediaStore();
    final Presets presets = new Presets(
            Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning", "deep cleaning"),
            Set.of("vacuum cleaner", "mop"),
            Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya", "Shah Alam"));

    private final SignedInProviders signedIn = new SignedInProviders(providers);
    private final PersonVerifier personVerifier = new PersonVerifier(verification, persons, clock);
    private final ProviderAnnouncer announcer = new ProviderAnnouncer(offerings, events, clock);

    final ProviderOnboarder onboarder = new ProviderOpenAccount(providers, personVerifier);
    final HelperAdder helperAdder = new ProviderAddHelper(signedIn, personVerifier, providers, announcer);
    final ProviderHelperJoiner helperJoiner = new ProviderJoinAsHelper(signedIn, providers, announcer);
    final HelperDeactivator helperDeactivator = new ProviderDeactivateHelper(signedIn, providers, announcer);
    final HelperReactivator helperReactivator = new ProviderReactivateHelper(signedIn, providers, announcer);
    final HelperRemover helperRemover = new ProviderRemoveHelper(signedIn, providers, announcer, persons, clock);
    final ProfilePhotoReplacer photoReplacer = new PersonReplaceProfilePhoto(signedIn, persons, verification, media);
    final ProfilePhotoUploader photoUploader = new PersonRequestProfilePhotoUpload(signedIn, media);
    final OfferingEditor offeringEditor = new ProviderEditOffering(signedIn, offerings, () -> presets, announcer);
    final WorkingHoursSetter workingHoursSetter = new ProviderSetWorkingHours(signedIn, offerings, announcer);
    final CalendarConnector calendarConnector = new ProviderConnectCalendar(signedIn, calendarReader, calendars);
    final ProviderCalendarSyncer calendarSyncer = new SyncProviderCalendars(
            calendars, providers, calendarReader, notifier, announcer, clock, Duration.ofDays(60));
    final PayoutAccountChanger payoutAccountChanger =
            new ProviderChangePayoutAccount(signedIn, persons, payoutVerifier, providers, notifier, announcer);
    final IdentityNumberRevealer identityNumberRevealer = new SupportRevealIdentityNumber(persons, clock);
    final PurgeDepartedIdentityData purger = new PurgeDepartedIdentityData(persons, media, clock);
    final ProviderCloser closer = new ProviderCloseAccount(signedIn, providers, openReservations, announcer, persons, clock);
    final HandleReservationRequestedIE reservationRequested = new HandleReservationRequestedIE(openReservations);
    final HandleReservationEndedIE reservationEnded = new HandleReservationEndedIE(openReservations);
    final HandleReservationCompletedIE reservationCompleted = new HandleReservationCompletedIE(openReservations);
    final HandleProviderSuspendedIE providerSuspended = new HandleProviderSuspendedIE(providers, announcer);
    final HandleProviderSuspensionLiftedIE suspensionLifted = new HandleProviderSuspensionLiftedIE(providers, announcer);
    final ProviderFinder providerFinder = new CustomerFindProviders(offerings, providers, persons);
    final ProviderPageViewer providerPageViewer = new CustomerViewProviderPage(providers, offerings, persons);

    void clockMovesTo(java.time.Instant at) {
        clock.advance(Duration.between(clock.instant(), at));
    }

    /** Azman verifies with his MyKad and opens Kemas Home. */
    OnboardProviderResponse azmanOpensKemasHome() {
        verification.finished("v-azman", CheckBuilder.azman().build());
        return onboarder.onboard(new OnboardProviderRequest(GOOGLE, AZMAN, "v-azman"));
    }

    /** Azman adds Siti, who is verified on his phone. Returns her person ID. */
    String azmanAddsSiti() {
        verification.finished("v-siti", CheckBuilder.siti().build());
        return helperAdder.add(new AddHelperRequest(GOOGLE, AZMAN, "v-siti")).personId();
    }

    /** Azman adds Nurul. Returns her person ID. */
    String azmanAddsNurul() {
        verification.finished("v-nurul", CheckBuilder.nurul().build());
        return helperAdder.add(new AddHelperRequest(GOOGLE, AZMAN, "v-nurul")).personId();
    }

    void theProviderVerifiesHisBankAccount() {
        payoutAccountChanger.change(new ChangePayoutAccountRequest(GOOGLE, AZMAN, "maybank"));
    }

    /** Kemas Home's offering: RM25 per helper per hour, RM20 travel, Request, in Salak Tinggi, Cyberjaya, Putrajaya. */
    EditOfferingRequest kemasHomeOffering() {
        return new EditOfferingRequest(
                GOOGLE,
                AZMAN,
                Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning"),
                Set.of("vacuum cleaner"),
                Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya"),
                2_500,
                2_000,
                "REQUEST",
                null,
                null,
                null,
                null);
    }

    /** Kemas Home is live: Azman is verified, his bank account is verified, Siti is added and the offering is set. */
    ProviderId kemasHomeGoesLive() {
        OnboardProviderResponse opened = azmanOpensKemasHome();
        theProviderVerifiesHisBankAccount();
        azmanAddsSiti();
        offeringEditor.edit(kemasHomeOffering());
        return new ProviderId(opened.providerId());
    }

    /** The provider asks for a place to upload a new face photo for a person on the team, and the photo arrives there. */
    String theProviderUploadsAPhotoOf(String personId) {
        String key = photoUploader
                .requestUpload(new com.homa.provider.usecase.dto.RequestProfilePhotoUploadRequest(
                        GOOGLE, AZMAN, personId, "image/jpeg", 200_000))
                .key();
        media.uploaded(key);
        return key;
    }
}
