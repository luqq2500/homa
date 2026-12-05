package com.homa.app;

import com.homa.provider.usecase.HomeownerFindProviders;
import com.homa.provider.usecase.HomeownerViewProviderPage;
import com.homa.provider.usecase.OwnerAddHelper;
import com.homa.provider.usecase.OwnerChangePayoutAccount;
import com.homa.provider.usecase.OwnerConnectCalendar;
import com.homa.provider.usecase.OwnerDeactivateHelper;
import com.homa.provider.usecase.OwnerEditOffering;
import com.homa.provider.usecase.OwnerJoinAsHelper;
import com.homa.provider.usecase.OwnerOnboardProvider;
import com.homa.provider.usecase.OwnerReactivateHelper;
import com.homa.provider.usecase.OwnerRemoveHelper;
import com.homa.provider.usecase.OwnerSetWorkingHours;
import com.homa.provider.usecase.PersonReplaceProfilePhoto;
import com.homa.provider.usecase.PersonVerifier;
import com.homa.provider.usecase.ProviderAnnouncer;
import com.homa.provider.usecase.SignedInOwners;
import com.homa.provider.usecase.SupportRevealIdentityNumber;
import com.homa.provider.usecase.SyncProviderCalendars;
import com.homa.provider.usecase.port.in.CalendarConnector;
import com.homa.provider.usecase.port.in.HelperAdder;
import com.homa.provider.usecase.port.in.HelperDeactivator;
import com.homa.provider.usecase.port.in.HelperReactivator;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.in.IdentityNumberRevealer;
import com.homa.provider.usecase.port.in.OfferingEditor;
import com.homa.provider.usecase.port.in.OwnerHelperJoiner;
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
import com.homa.provider.usecase.port.out.OwnerNotifier;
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
import com.homa.provider.infra.transport.client.PushOwnerNotifier;
import com.homa.provider.infra.transport.messaging.CalendarSyncSchedule;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.push.LoggingPushSender;
import com.homa.shared.push.PushSender;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Wires the Provider context: its stores, the external services it calls, and each usecase behind its {@code port/in}
 * interface, inside a transaction. The identity number key and the gateways' addresses and keys come from outside.
 */
@Configuration
class ProviderConfiguration {

    @Bean
    TransactionalUsecases transactionalUsecases(PlatformTransactionManager transactions) {
        return new TransactionalUsecases(transactions);
    }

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
    OwnerNotifier ownerNotifier(PushSender push) {
        return new PushOwnerNotifier(push);
    }

    @Bean
    ProviderIEPublisher providerIEPublisher(OutboxPublisher outbox) {
        return new OutboxProviderIEPublisher(outbox);
    }

    // Collaborators the usecases share

    @Bean
    SignedInOwners signedInOwners(ProviderRepository providers) {
        return new SignedInOwners(providers);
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
        return transaction.wrap(ProviderOnboarder.class, new OwnerOnboardProvider(providers, personVerifier));
    }

    @Bean
    HelperAdder helperAdder(
            TransactionalUsecases transaction,
            SignedInOwners owners,
            PersonVerifier personVerifier,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        return transaction.wrap(HelperAdder.class, new OwnerAddHelper(owners, personVerifier, providers, announcer));
    }

    @Bean
    OwnerHelperJoiner ownerHelperJoiner(
            TransactionalUsecases transaction,
            SignedInOwners owners,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        return transaction.wrap(OwnerHelperJoiner.class, new OwnerJoinAsHelper(owners, providers, announcer));
    }

    @Bean
    HelperDeactivator helperDeactivator(
            TransactionalUsecases transaction,
            SignedInOwners owners,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        return transaction.wrap(HelperDeactivator.class, new OwnerDeactivateHelper(owners, providers, announcer));
    }

    @Bean
    HelperReactivator helperReactivator(
            TransactionalUsecases transaction,
            SignedInOwners owners,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        return transaction.wrap(HelperReactivator.class, new OwnerReactivateHelper(owners, providers, announcer));
    }

    @Bean
    HelperRemover helperRemover(
            TransactionalUsecases transaction,
            SignedInOwners owners,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        return transaction.wrap(HelperRemover.class, new OwnerRemoveHelper(owners, providers, announcer));
    }

    @Bean
    ProfilePhotoReplacer profilePhotoReplacer(
            TransactionalUsecases transaction,
            SignedInOwners owners,
            PersonRepository persons,
            IdentityVerificationService verification) {
        return transaction.wrap(ProfilePhotoReplacer.class, new PersonReplaceProfilePhoto(owners, persons, verification));
    }

    @Bean
    OfferingEditor offeringEditor(
            TransactionalUsecases transaction,
            SignedInOwners owners,
            OfferingRepository offerings,
            PresetCatalog presets,
            ProviderAnnouncer announcer) {
        return transaction.wrap(OfferingEditor.class, new OwnerEditOffering(owners, offerings, presets, announcer));
    }

    @Bean
    WorkingHoursSetter workingHoursSetter(
            TransactionalUsecases transaction,
            SignedInOwners owners,
            OfferingRepository offerings,
            ProviderAnnouncer announcer) {
        return transaction.wrap(WorkingHoursSetter.class, new OwnerSetWorkingHours(owners, offerings, announcer));
    }

    @Bean
    CalendarConnector calendarConnector(
            TransactionalUsecases transaction,
            SignedInOwners owners,
            ExternalCalendarReader reader,
            CalendarSyncRepository calendars) {
        return transaction.wrap(CalendarConnector.class, new OwnerConnectCalendar(owners, reader, calendars));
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
            OwnerNotifier notifier,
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
            SignedInOwners owners,
            PersonRepository persons,
            PayoutAccountVerifier verifier,
            ProviderRepository providers,
            OwnerNotifier notifier,
            ProviderAnnouncer announcer) {
        return transaction.wrap(
                PayoutAccountChanger.class,
                new OwnerChangePayoutAccount(owners, persons, verifier, providers, notifier, announcer));
    }

    @Bean
    IdentityNumberRevealer identityNumberRevealer(
            TransactionalUsecases transaction, PersonRepository persons, Clock clock) {
        return transaction.wrap(IdentityNumberRevealer.class, new SupportRevealIdentityNumber(persons, clock));
    }

    @Bean
    ProviderFinder providerFinder(
            TransactionalUsecases transaction, OfferingRepository offerings, ProviderRepository providers) {
        return transaction.wrap(ProviderFinder.class, new HomeownerFindProviders(offerings, providers));
    }

    @Bean
    ProviderPageViewer providerPageViewer(
            TransactionalUsecases transaction, ProviderRepository providers, OfferingRepository offerings) {
        return transaction.wrap(ProviderPageViewer.class, new HomeownerViewProviderPage(providers, offerings));
    }

    @Bean
    CalendarSyncSchedule calendarSyncSchedule(ProviderCalendarSyncer syncer) {
        return new CalendarSyncSchedule(syncer);
    }
}
