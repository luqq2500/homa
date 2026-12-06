package com.homa.app;

import com.homa.provider.infra.event.ProviderEventListeners;
import com.homa.provider.infra.persistent.JdbcOpenReservations;
import com.homa.provider.usecase.CustomerFindProviders;
import com.homa.provider.usecase.ProviderCloseAccount;
import com.homa.provider.usecase.ie.HandleProviderSuspendedIE;
import com.homa.provider.usecase.ie.HandleProviderSuspensionLiftedIE;
import com.homa.provider.usecase.ie.HandleReservationCompletedIE;
import com.homa.provider.usecase.ie.HandleReservationEndedIE;
import com.homa.provider.usecase.ie.HandleReservationRequestedIE;
import com.homa.provider.usecase.port.in.ProviderCloser;
import com.homa.provider.usecase.port.in.ProviderSuspendedIEHandler;
import com.homa.provider.usecase.port.in.ProviderSuspensionLiftedIEHandler;
import com.homa.provider.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.provider.usecase.port.in.ReservationEndedIEHandler;
import com.homa.provider.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.provider.usecase.port.out.OpenReservationRepository;
import com.homa.shared.outbox.ProcessedMessageStore;
import com.homa.provider.usecase.CustomerViewProviderPage;
import com.homa.provider.usecase.ProviderAddHelper;
import com.homa.provider.usecase.ProviderChangePayoutAccount;
import com.homa.provider.usecase.ProviderConnectCalendar;
import com.homa.provider.usecase.ProviderDeactivateHelper;
import com.homa.provider.usecase.ProviderEditOffering;
import com.homa.provider.usecase.ProviderJoinAsHelper;
import com.homa.provider.usecase.ProviderOpenAccount;
import com.homa.provider.usecase.ProviderReactivateHelper;
import com.homa.provider.usecase.ProviderRemoveHelper;
import com.homa.provider.usecase.ProviderSetWorkingHours;
import com.homa.provider.infra.persistent.S3MediaStore;
import com.homa.provider.usecase.PersonReplaceProfilePhoto;
import com.homa.provider.usecase.PersonRequestProfilePhotoUpload;
import com.homa.provider.usecase.port.in.ProfilePhotoUploader;
import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.shared.media.S3Files;
import com.homa.provider.usecase.PersonVerifier;
import com.homa.provider.usecase.ProviderAnnouncer;
import com.homa.provider.usecase.SignedInProviders;
import com.homa.provider.usecase.SupportRevealIdentityNumber;
import com.homa.provider.usecase.SyncProviderCalendars;
import com.homa.provider.usecase.port.in.CalendarConnector;
import com.homa.provider.usecase.port.in.HelperAdder;
import com.homa.provider.usecase.port.in.HelperDeactivator;
import com.homa.provider.usecase.port.in.HelperReactivator;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.in.IdentityNumberRevealer;
import com.homa.provider.usecase.port.in.OfferingEditor;
import com.homa.provider.usecase.port.in.ProviderHelperJoiner;
import com.homa.provider.usecase.port.in.PayoutAccountChanger;
import com.homa.provider.usecase.port.in.ProfilePhotoReplacer;
import com.homa.provider.usecase.port.in.ProviderCalendarSyncer;
import com.homa.provider.usecase.port.in.ProviderFinder;
import com.homa.provider.usecase.port.in.ProviderOnboarder;
import com.homa.provider.usecase.port.in.ProviderPageViewer;
import com.homa.provider.usecase.port.in.WorkingHoursSetter;
import com.homa.provider.usecase.port.out.CalendarSyncRepository;
import com.homa.provider.usecase.port.out.ExternalCalendarReader;
import com.homa.provider.usecase.port.out.IdentityVerificationService;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.ProviderNotifier;
import com.homa.provider.usecase.port.out.PayoutAccountVerifier;
import com.homa.provider.usecase.port.out.PersonRepository;
import com.homa.provider.usecase.port.out.PresetCatalog;
import com.homa.provider.usecase.port.out.ProviderIEPublisher;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.infra.event.OutboxProviderIEPublisher;
import com.homa.provider.infra.persistent.JdbcCalendars;
import com.homa.provider.infra.persistent.JdbcOfferings;
import com.homa.provider.infra.persistent.JdbcPersons;
import com.homa.provider.infra.persistent.JdbcPresetCatalog;
import com.homa.provider.infra.persistent.JdbcProviders;
import com.homa.provider.infra.persistent.SecretBox;
import com.homa.provider.infra.transport.client.CalendarGatewayClient;
import com.homa.provider.infra.transport.client.IdentityVerificationClient;
import com.homa.provider.infra.transport.client.PayoutAccountVerifierClient;
import com.homa.provider.infra.transport.client.PushProviderNotifier;
import com.homa.provider.infra.transport.messaging.CalendarSyncSchedule;
import com.homa.provider.infra.transport.messaging.IdentityDataPurgeSchedule;
import com.homa.provider.usecase.PurgeDepartedIdentityData;
import com.homa.provider.usecase.port.in.IdentityDataPurger;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.push.LoggingPushSender;
import com.homa.shared.push.PushSender;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Wires the Provider context: its stores, the external services it calls, and each usecase behind its {@code port/in}
 * interface, inside a transaction. The identity number key and the gateways' addresses and keys come from outside.
 */
@Configuration
class ProviderConfiguration {

    // Persistence

    @Bean
    SecretBox identityNumberSecrets(@Value("${homa.provider.identity-number-key}") String masterKey) {
        return new SecretBox(masterKey);
    }

    @Bean
    PersonRepository personRepository(JdbcClient jdbc, SecretBox identityNumberSecrets) {
        return new JdbcPersons(jdbc, identityNumberSecrets);
    }

    @Bean
    ProviderRepository providerRepository(JdbcClient jdbc) {
        return new JdbcProviders(jdbc);
    }

    @Bean
    OfferingRepository offeringRepository(JdbcClient jdbc) {
        return new JdbcOfferings(jdbc);
    }

    @Bean
    OpenReservationRepository openReservationRepository(JdbcClient jdbc) {
        return new JdbcOpenReservations(jdbc);
    }

    @Bean
    CalendarSyncRepository calendarSyncRepository(JdbcClient jdbc) {
        return new JdbcCalendars(jdbc);
    }

    @Bean
    PresetCatalog presetCatalog(JdbcClient jdbc) {
        return new JdbcPresetCatalog(jdbc);
    }

    // External services and events

    @Bean
    IdentityVerificationService identityVerificationService(
            @Value("${homa.gateway.identity.url:}") String url, @Value("${homa.gateway.identity.api-key:}") String key) {
        return new IdentityVerificationClient(url, key);
    }

    @Bean
    PayoutAccountVerifier payoutAccountVerifier(
            @Value("${homa.gateway.payments.url:}") String url, @Value("${homa.gateway.payments.api-key:}") String key) {
        return new PayoutAccountVerifierClient(url, key);
    }

    @Bean
    ExternalCalendarReader externalCalendarReader(
            @Value("${homa.gateway.calendar.url:}") String url, @Value("${homa.gateway.calendar.api-key:}") String key) {
        return new CalendarGatewayClient(url, key);
    }

    /** Stands in for the push service until one is chosen: it only logs what it would send. */
    @Bean
    PushSender pushSender() {
        return new LoggingPushSender();
    }

    @Bean
    ProviderNotifier providerNotifier(PushSender push) {
        return new PushProviderNotifier(push);
    }

    @Bean
    ProviderIEPublisher providerIEPublisher(OutboxPublisher outbox) {
        return new OutboxProviderIEPublisher(outbox);
    }

    // Collaborators the usecases share

    @Bean
    SignedInProviders signedInProviders(ProviderRepository providers) {
        return new SignedInProviders(providers);
    }

    @Bean
    PersonVerifier personVerifier(IdentityVerificationService verification, PersonRepository persons, Clock clock) {
        return new PersonVerifier(verification, persons, clock);
    }

    @Bean
    ProviderAnnouncer providerAnnouncer(OfferingRepository offerings, ProviderIEPublisher publisher, Clock clock) {
        return new ProviderAnnouncer(offerings, publisher, clock);
    }

    // Usecases: each is one transaction

    @Bean
    ProviderOnboarder providerOnboarder(
            TransactionalUsecases transaction, ProviderRepository providers, PersonVerifier personVerifier) {
        return transaction.wrap(ProviderOnboarder.class, new ProviderOpenAccount(providers, personVerifier));
    }

    @Bean
    HelperAdder helperAdder(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            PersonVerifier personVerifier,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        return transaction.wrap(HelperAdder.class, new ProviderAddHelper(signedIn, personVerifier, providers, announcer));
    }

    @Bean
    ProviderHelperJoiner providerHelperJoiner(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        return transaction.wrap(ProviderHelperJoiner.class, new ProviderJoinAsHelper(signedIn, providers, announcer));
    }

    @Bean
    HelperDeactivator helperDeactivator(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        return transaction.wrap(HelperDeactivator.class, new ProviderDeactivateHelper(signedIn, providers, announcer));
    }

    @Bean
    HelperReactivator helperReactivator(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        return transaction.wrap(HelperReactivator.class, new ProviderReactivateHelper(signedIn, providers, announcer));
    }

    @Bean
    HelperRemover helperRemover(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            ProviderRepository providers,
            ProviderAnnouncer announcer,
            PersonRepository persons,
            Clock clock) {
        return transaction.wrap(
                HelperRemover.class, new ProviderRemoveHelper(signedIn, providers, announcer, persons, clock));
    }

    @Bean
    ProfilePhotoReplacer profilePhotoReplacer(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            PersonRepository persons,
            IdentityVerificationService verification,
            MediaStore media) {
        return transaction.wrap(
                ProfilePhotoReplacer.class, new PersonReplaceProfilePhoto(signedIn, persons, verification, media));
    }

    @Bean
    ProfilePhotoUploader providerProfilePhotoUploader(
            TransactionalUsecases transaction, SignedInProviders signedIn, MediaStore media) {
        return transaction.wrap(ProfilePhotoUploader.class, new PersonRequestProfilePhotoUpload(signedIn, media));
    }

    @Bean
    MediaStore providerMediaStore(S3Files files) {
        return new S3MediaStore(files);
    }

    @Bean
    OfferingEditor offeringEditor(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            OfferingRepository offerings,
            PresetCatalog presets,
            ProviderAnnouncer announcer) {
        return transaction.wrap(OfferingEditor.class, new ProviderEditOffering(signedIn, offerings, presets, announcer));
    }

    @Bean
    WorkingHoursSetter workingHoursSetter(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            OfferingRepository offerings,
            ProviderAnnouncer announcer) {
        return transaction.wrap(WorkingHoursSetter.class, new ProviderSetWorkingHours(signedIn, offerings, announcer));
    }

    @Bean
    CalendarConnector calendarConnector(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            ExternalCalendarReader reader,
            CalendarSyncRepository calendars) {
        return transaction.wrap(CalendarConnector.class, new ProviderConnectCalendar(signedIn, reader, calendars));
    }

    /**
     * The whole sync is one transaction, so it holds one connection while it waits on the calendar service. That is
     * acceptable while there are few providers; it should be split per provider when there are many.
     */
    @Bean
    ProviderCalendarSyncer providerCalendarSyncer(
            TransactionalUsecases transaction,
            CalendarSyncRepository calendars,
            ProviderRepository providers,
            ExternalCalendarReader reader,
            ProviderNotifier notifier,
            ProviderAnnouncer announcer,
            Clock clock,
            @Value("${homa.provider.calendar-horizon:P60D}") Duration horizon) {
        return transaction.wrap(
                ProviderCalendarSyncer.class,
                new SyncProviderCalendars(calendars, providers, reader, notifier, announcer, clock, horizon));
    }

    @Bean
    PayoutAccountChanger payoutAccountChanger(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            PersonRepository persons,
            PayoutAccountVerifier verifier,
            ProviderRepository providers,
            ProviderNotifier notifier,
            ProviderAnnouncer announcer) {
        return transaction.wrap(
                PayoutAccountChanger.class,
                new ProviderChangePayoutAccount(signedIn, persons, verifier, providers, notifier, announcer));
    }

    @Bean
    IdentityNumberRevealer identityNumberRevealer(
            TransactionalUsecases transaction, PersonRepository persons, Clock clock) {
        return transaction.wrap(IdentityNumberRevealer.class, new SupportRevealIdentityNumber(persons, clock));
    }

    @Bean
    ProviderFinder providerFinder(
            TransactionalUsecases transaction,
            OfferingRepository offerings,
            ProviderRepository providers,
            PersonRepository persons) {
        return transaction.wrap(ProviderFinder.class, new CustomerFindProviders(offerings, providers, persons));
    }

    @Bean
    ProviderPageViewer providerPageViewer(
            TransactionalUsecases transaction,
            ProviderRepository providers,
            OfferingRepository offerings,
            PersonRepository persons) {
        return transaction.wrap(ProviderPageViewer.class, new CustomerViewProviderPage(providers, offerings, persons));
    }

    @Bean
    ProviderCloser providerCloser(
            TransactionalUsecases transaction,
            SignedInProviders signedIn,
            ProviderRepository providers,
            OpenReservationRepository openReservations,
            ProviderAnnouncer announcer,
            PersonRepository persons,
            Clock clock) {
        return transaction.wrap(
                ProviderCloser.class,
                new ProviderCloseAccount(signedIn, providers, openReservations, announcer, persons, clock));
    }

    @Bean
    ReservationRequestedIEHandler providerReservationRequestedIEHandler(
            TransactionalUsecases transaction, OpenReservationRepository openReservations) {
        return transaction.wrap(ReservationRequestedIEHandler.class, new HandleReservationRequestedIE(openReservations));
    }

    @Bean
    ReservationEndedIEHandler providerReservationEndedIEHandler(
            TransactionalUsecases transaction, OpenReservationRepository openReservations) {
        return transaction.wrap(ReservationEndedIEHandler.class, new HandleReservationEndedIE(openReservations));
    }

    @Bean
    ReservationCompletedIEHandler providerReservationCompletedIEHandler(
            TransactionalUsecases transaction, OpenReservationRepository openReservations) {
        return transaction.wrap(ReservationCompletedIEHandler.class, new HandleReservationCompletedIE(openReservations));
    }

    @Bean
    ProviderSuspendedIEHandler providerSuspendedIEHandler(
            TransactionalUsecases transaction, ProviderRepository providers, ProviderAnnouncer announcer) {
        return transaction.wrap(ProviderSuspendedIEHandler.class, new HandleProviderSuspendedIE(providers, announcer));
    }

    @Bean
    ProviderSuspensionLiftedIEHandler providerSuspensionLiftedIEHandler(
            TransactionalUsecases transaction, ProviderRepository providers, ProviderAnnouncer announcer) {
        return transaction.wrap(
                ProviderSuspensionLiftedIEHandler.class, new HandleProviderSuspensionLiftedIE(providers, announcer));
    }

    @Bean
    ProviderEventListeners providerEventListeners(
            ProcessedMessageStore processed,
            ReservationRequestedIEHandler requested,
            ReservationEndedIEHandler ended,
            ReservationCompletedIEHandler completed,
            ProviderSuspendedIEHandler suspended,
            ProviderSuspensionLiftedIEHandler suspensionLifted) {
        return new ProviderEventListeners(processed, requested, ended, completed, suspended, suspensionLifted);
    }

    @Bean
    CalendarSyncSchedule calendarSyncSchedule(ProviderCalendarSyncer syncer) {
        return new CalendarSyncSchedule(syncer);
    }

    @Bean
    IdentityDataPurger identityDataPurger(
            TransactionalUsecases transaction, PersonRepository persons, MediaStore media, Clock clock) {
        return transaction.wrap(IdentityDataPurger.class, new PurgeDepartedIdentityData(persons, media, clock));
    }

    @Bean
    IdentityDataPurgeSchedule identityDataPurgeSchedule(IdentityDataPurger purger) {
        return new IdentityDataPurgeSchedule(purger);
    }
}
