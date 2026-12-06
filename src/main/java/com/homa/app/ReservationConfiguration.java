package com.homa.app;

import com.homa.reservation.usecase.port.in.PersonalDataExporter;
import com.homa.reservation.usecase.SupportExportReservationData;
import com.homa.reservation.infra.event.OutboxReservationIEPublisher;
import com.homa.reservation.infra.event.ReservationEventListeners;
import com.homa.reservation.infra.persistent.JdbcCheckouts;
import com.homa.reservation.infra.persistent.JdbcCustomerProfiles;
import com.homa.reservation.infra.persistent.JdbcCustomerSchedules;
import com.homa.reservation.infra.persistent.JdbcProviderSchedules;
import com.homa.reservation.infra.persistent.JdbcProviderTerms;
import com.homa.reservation.infra.persistent.JdbcReservations;
import com.homa.reservation.infra.security.SignedInUserResolver;
import com.homa.reservation.infra.transport.ReservationExceptionHandler;
import com.homa.reservation.infra.transport.client.PushReservationNotifier;
import com.homa.reservation.infra.transport.controller.ReservationCancellationController;
import com.homa.reservation.infra.transport.controller.ReservationController;
import com.homa.reservation.infra.transport.controller.ReservationEvidenceController;
import com.homa.reservation.infra.transport.messaging.CompletionReminderSchedule;
import com.homa.reservation.infra.transport.messaging.RequestExpirySchedule;
import com.homa.reservation.usecase.CustomerStartCheckout;
import com.homa.reservation.usecase.CustomerWithdrawReservation;
import com.homa.reservation.usecase.ExpireUnansweredRequests;
import com.homa.reservation.usecase.ProviderAcceptReservation;
import com.homa.reservation.infra.persistent.S3MediaStore;
import com.homa.reservation.usecase.ProviderCompleteJob;
import com.homa.reservation.usecase.ProviderRequestAfterPhotoUpload;
import com.homa.reservation.usecase.port.in.AfterPhotoUploader;
import com.homa.reservation.usecase.port.out.MediaStore;
import com.homa.shared.media.S3Files;
import com.homa.reservation.usecase.ProviderDeclineReservation;
import com.homa.reservation.usecase.RemindProvidersToComplete;
import com.homa.reservation.usecase.ViewReservation;
import com.homa.reservation.usecase.SupportReadCompletionPhotos;
import com.homa.reservation.usecase.ie.HandleCustomerProfileChangedIE;
import com.homa.reservation.usecase.ie.HandleNoShowConfirmedIE;
import com.homa.reservation.usecase.ie.HandlePaymentConfirmedIE;
import com.homa.reservation.usecase.ie.HandleProviderCalendarSyncedIE;
import com.homa.reservation.usecase.ie.HandleProviderSuspendedIE;
import com.homa.reservation.usecase.ie.HandleProviderTermsChangedIE;
import com.homa.reservation.usecase.port.in.CheckoutStarter;
import com.homa.reservation.usecase.port.in.CompletionPhotoReader;
import com.homa.reservation.infra.persistent.JdbcOpenReports;
import com.homa.reservation.infra.transport.messaging.ReservationDataAnonymiserSchedule;
import com.homa.reservation.usecase.AnonymiseExpiredReservationData;
import com.homa.reservation.usecase.ie.HandleCustomerDataErasedIE;
import com.homa.reservation.usecase.ie.HandleReportOpenedIE;
import com.homa.reservation.usecase.ie.HandleReportResolvedIE;
import com.homa.reservation.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.reservation.usecase.port.in.ReportOpenedIEHandler;
import com.homa.reservation.usecase.port.in.ReportResolvedIEHandler;
import com.homa.reservation.usecase.port.in.ReservationDataAnonymiser;
import com.homa.reservation.usecase.port.out.OpenReports;
import com.homa.reservation.usecase.port.in.NoShowConfirmedIEHandler;
import com.homa.reservation.usecase.port.in.ProviderSuspendedIEHandler;
import com.homa.reservation.usecase.port.in.CustomerProfileChangedIEHandler;
import com.homa.reservation.usecase.port.in.PaymentConfirmedIEHandler;
import com.homa.reservation.usecase.port.in.ProviderCalendarSyncedIEHandler;
import com.homa.reservation.usecase.port.in.ProviderTermsChangedIEHandler;
import com.homa.reservation.usecase.port.in.CompletionReminder;
import com.homa.reservation.usecase.CustomerCancelReservation;
import com.homa.reservation.usecase.CustomerQuoteCancellation;
import com.homa.reservation.usecase.ProviderCancelReservation;
import com.homa.reservation.usecase.port.in.CancellationQuoter;
import com.homa.reservation.usecase.port.in.JobCompleter;
import com.homa.reservation.usecase.port.in.ProviderReservationCanceller;
import com.homa.reservation.usecase.port.in.ReservationCanceller;
import com.homa.reservation.usecase.port.in.RequestExpirer;
import com.homa.reservation.usecase.port.in.ReservationAcceptor;
import com.homa.reservation.usecase.port.in.ReservationDecliner;
import com.homa.reservation.usecase.port.in.ReservationViewer;
import com.homa.reservation.usecase.port.in.ReservationWithdrawer;
import com.homa.reservation.usecase.port.out.CheckoutRepository;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.outbox.ProcessedMessageStore;
import com.homa.shared.push.PushSender;
import com.homa.shared.security.SignInTokenVerifier;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Wires the Reservation context: its stores, its event publisher, each usecase behind its {@code port/in} interface
 * inside a transaction, the listeners for the events it consumes, the schedules that expire unanswered requests and
 * remind providers to complete their jobs, and its REST API.
 */
@Configuration
class ReservationConfiguration implements WebMvcConfigurer {

    private final SignedInUserResolver signedIn;

    ReservationConfiguration(SignedInUserResolver signedIn) {
        this.signedIn = signedIn;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
    }

    @Bean
    static SignedInUserResolver signedInUserResolver(
            SignInTokenVerifier verifier,
            @Value("${homa.reservation.support-agents:${homa.provider.support-agents:}}") List<String> supportAgentEmails) {
        return new SignedInUserResolver(verifier, new HashSet<>(supportAgentEmails));
    }

    // Stores and events

    @Bean
    CustomerProfileRepository customerProfileRepository(JdbcClient jdbc) {
        return new JdbcCustomerProfiles(jdbc);
    }

    @Bean
    ProviderTermsRepository providerTermsRepository(JdbcClient jdbc) {
        return new JdbcProviderTerms(jdbc);
    }

    @Bean
    ProviderScheduleRepository providerScheduleRepository(JdbcClient jdbc) {
        return new JdbcProviderSchedules(jdbc);
    }

    @Bean
    CustomerScheduleRepository customerScheduleRepository(JdbcClient jdbc) {
        return new JdbcCustomerSchedules(jdbc);
    }

    @Bean
    CheckoutRepository checkoutRepository(JdbcClient jdbc) {
        return new JdbcCheckouts(jdbc);
    }

    @Bean
    ReservationRepository reservationRepository(JdbcClient jdbc) {
        return new JdbcReservations(jdbc);
    }

    @Bean
    ReservationIEPublisher reservationIEPublisher(OutboxPublisher outbox) {
        return new OutboxReservationIEPublisher(outbox);
    }

    @Bean
    ReservationNotifier reservationNotifier(PushSender push) {
        return new PushReservationNotifier(push);
    }

    // Usecases

    @Bean
    CheckoutStarter checkoutStarter(
            TransactionalUsecases transaction,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            CheckoutRepository checkouts,
            ReservationIEPublisher publisher,
            Clock clock) {
        return transaction.wrap(
                CheckoutStarter.class,
                new CustomerStartCheckout(
                        customers, providers, providerSchedules, customerSchedules, checkouts, publisher, clock));
    }

    @Bean
    ReservationAcceptor reservationAcceptor(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ReservationNotifier notifier,
            Clock clock) {
        return transaction.wrap(
                ReservationAcceptor.class, new ProviderAcceptReservation(reservations, customers, providers, notifier, clock));
    }

    @Bean
    ReservationDecliner reservationDecliner(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            ReservationNotifier notifier,
            Clock clock) {
        return transaction.wrap(
                ReservationDecliner.class,
                new ProviderDeclineReservation(
                        reservations,
                        customers,
                        providers,
                        providerSchedules,
                        customerSchedules,
                        publisher,
                        notifier,
                        clock));
    }

    @Bean
    ReservationWithdrawer reservationWithdrawer(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        return transaction.wrap(
                ReservationWithdrawer.class,
                new CustomerWithdrawReservation(
                        reservations, customers, providers, providerSchedules, customerSchedules, publisher, clock));
    }

    @Bean
    CancellationQuoter cancellationQuoter(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            Clock clock) {
        return transaction.wrap(
                CancellationQuoter.class, new CustomerQuoteCancellation(reservations, customers, providers, clock));
    }

    @Bean
    ReservationCanceller reservationCanceller(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        return transaction.wrap(
                ReservationCanceller.class,
                new CustomerCancelReservation(
                        reservations, customers, providers, providerSchedules, customerSchedules, publisher, clock));
    }

    @Bean
    ProviderReservationCanceller providerReservationCanceller(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        return transaction.wrap(
                ProviderReservationCanceller.class,
                new ProviderCancelReservation(
                        reservations, customers, providers, providerSchedules, customerSchedules, publisher, clock));
    }

    @Bean
    RequestExpirer requestExpirer(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            ReservationNotifier notifier,
            Clock clock) {
        return transaction.wrap(
                RequestExpirer.class,
                new ExpireUnansweredRequests(
                        reservations,
                        customers,
                        providers,
                        providerSchedules,
                        customerSchedules,
                        publisher,
                        notifier,
                        clock));
    }

    @Bean
    JobCompleter jobCompleter(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            ReservationNotifier notifier,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(
                JobCompleter.class,
                new ProviderCompleteJob(
                        reservations,
                        customers,
                        providers,
                        providerSchedules,
                        customerSchedules,
                        publisher,
                        notifier,
                        media,
                        clock));
    }

    @Bean
    AfterPhotoUploader afterPhotoUploader(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            MediaStore media) {
        return transaction.wrap(
                AfterPhotoUploader.class, new ProviderRequestAfterPhotoUpload(reservations, customers, providers, media));
    }

    @Bean
    MediaStore reservationMediaStore(S3Files files) {
        return new S3MediaStore(files);
    }

    @Bean
    CompletionReminder completionReminder(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            ProviderTermsRepository providers,
            ReservationNotifier notifier,
            Clock clock) {
        return transaction.wrap(
                CompletionReminder.class, new RemindProvidersToComplete(reservations, providers, notifier, clock));
    }

    @Bean
    ReservationViewer reservationViewer(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            MediaStore media) {
        return transaction.wrap(ReservationViewer.class, new ViewReservation(reservations, customers, providers, media));
    }

    @Bean
    CompletionPhotoReader completionPhotoReader(
            TransactionalUsecases transaction, ReservationRepository reservations, MediaStore media) {
        return transaction.wrap(CompletionPhotoReader.class, new SupportReadCompletionPhotos(reservations, media));
    }

    // Events Reservation consumes

    @Bean
    PaymentConfirmedIEHandler paymentConfirmedIEHandler(
            TransactionalUsecases transaction,
            CheckoutRepository checkouts,
            ReservationRepository reservations,
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            ReservationNotifier notifier,
            Clock clock) {
        return transaction.wrap(
                PaymentConfirmedIEHandler.class,
                new HandlePaymentConfirmedIE(
                        checkouts,
                        reservations,
                        customers,
                        providers,
                        providerSchedules,
                        customerSchedules,
                        publisher,
                        notifier,
                        clock));
    }

    @Bean
    ProviderTermsChangedIEHandler providerTermsChangedIEHandler(
            TransactionalUsecases transaction, ProviderTermsRepository terms, ProviderScheduleRepository schedules) {
        return transaction.wrap(ProviderTermsChangedIEHandler.class, new HandleProviderTermsChangedIE(terms, schedules));
    }

    @Bean
    ProviderCalendarSyncedIEHandler providerCalendarSyncedIEHandler(
            TransactionalUsecases transaction, ProviderScheduleRepository schedules) {
        return transaction.wrap(ProviderCalendarSyncedIEHandler.class, new HandleProviderCalendarSyncedIE(schedules));
    }

    @Bean
    CustomerProfileChangedIEHandler customerProfileChangedIEHandler(
            TransactionalUsecases transaction, CustomerProfileRepository customers) {
        return transaction.wrap(CustomerProfileChangedIEHandler.class, new HandleCustomerProfileChangedIE(customers));
    }

    @Bean
    NoShowConfirmedIEHandler noShowConfirmedIEHandler(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        return transaction.wrap(
                NoShowConfirmedIEHandler.class,
                new HandleNoShowConfirmedIE(reservations, providerSchedules, customerSchedules, publisher, clock));
    }

    @Bean
    ProviderSuspendedIEHandler reservationProviderSuspendedIEHandler(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        return transaction.wrap(
                ProviderSuspendedIEHandler.class,
                new HandleProviderSuspendedIE(reservations, providerSchedules, customerSchedules, publisher, clock));
    }

    @Bean
    OpenReports reservationOpenReports(JdbcClient jdbc) {
        return new JdbcOpenReports(jdbc);
    }

    @Bean
    ReportOpenedIEHandler reservationReportOpenedIEHandler(TransactionalUsecases transaction, OpenReports openReports) {
        return transaction.wrap(ReportOpenedIEHandler.class, new HandleReportOpenedIE(openReports));
    }

    @Bean
    ReportResolvedIEHandler reservationReportResolvedIEHandler(TransactionalUsecases transaction, OpenReports openReports) {
        return transaction.wrap(ReportResolvedIEHandler.class, new HandleReportResolvedIE(openReports));
    }

    @Bean
    CustomerDataErasedIEHandler reservationCustomerDataErasedIEHandler(
            TransactionalUsecases transaction,
            CustomerProfileRepository customers,
            ReservationRepository reservations,
            MediaStore media) {
        return transaction.wrap(
                CustomerDataErasedIEHandler.class, new HandleCustomerDataErasedIE(customers, reservations, media));
    }

    @Bean
    ReservationDataAnonymiser reservationDataAnonymiser(
            TransactionalUsecases transaction,
            ReservationRepository reservations,
            OpenReports openReports,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(
                ReservationDataAnonymiser.class,
                new AnonymiseExpiredReservationData(reservations, openReports, media, clock));
    }

    @Bean
    ReservationDataAnonymiserSchedule reservationDataAnonymiserSchedule(ReservationDataAnonymiser anonymiser) {
        return new ReservationDataAnonymiserSchedule(anonymiser);
    }

    @Bean
    ReservationEventListeners reservationEventListeners(
            ProcessedMessageStore processed,
            PaymentConfirmedIEHandler paymentConfirmed,
            ProviderTermsChangedIEHandler providerTermsChanged,
            ProviderCalendarSyncedIEHandler calendarSynced,
            CustomerProfileChangedIEHandler customerProfileChanged,
            NoShowConfirmedIEHandler noShowConfirmed,
            ProviderSuspendedIEHandler providerSuspended,
            ReportOpenedIEHandler reportOpened,
            ReportResolvedIEHandler reportResolved,
            CustomerDataErasedIEHandler customerDataErased) {
        return new ReservationEventListeners(
                processed,
                paymentConfirmed,
                providerTermsChanged,
                calendarSynced,
                customerProfileChanged,
                noShowConfirmed,
                providerSuspended,
                reportOpened,
                reportResolved,
                customerDataErased);
    }

    // Delivery

    @Bean
    ReservationController reservationController(
            CheckoutStarter checkoutStarter,
            ReservationViewer viewer,
            ReservationAcceptor acceptor,
            ReservationDecliner decliner,
            ReservationWithdrawer withdrawer,
            JobCompleter completer,
            AfterPhotoUploader uploader) {
        return new ReservationController(checkoutStarter, viewer, acceptor, decliner, withdrawer, completer, uploader);
    }

    @Bean
    ReservationCancellationController reservationCancellationController(
            CancellationQuoter quoter, ReservationCanceller canceller, ProviderReservationCanceller providerCanceller) {
        return new ReservationCancellationController(quoter, canceller, providerCanceller);
    }

    @Bean
    ReservationEvidenceController reservationEvidenceController(CompletionPhotoReader reader) {
        return new ReservationEvidenceController(reader);
    }

    @Bean
    ReservationExceptionHandler reservationExceptionHandler() {
        return new ReservationExceptionHandler();
    }

    @Bean
    RequestExpirySchedule requestExpirySchedule(RequestExpirer expirer) {
        return new RequestExpirySchedule(expirer);
    }

    @Bean
    CompletionReminderSchedule completionReminderSchedule(CompletionReminder reminder) {
        return new CompletionReminderSchedule(reminder);
    }


    @Bean
    PersonalDataExporter reservationPersonalDataExporter(
            TransactionalUsecases transaction, CustomerProfileRepository customers, ReservationRepository reservations) {
        return transaction.wrap(PersonalDataExporter.class, new SupportExportReservationData(customers, reservations));
    }
}
