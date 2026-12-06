package com.homa.app;

import com.homa.support.usecase.port.in.PersonalDataExporter;
import com.homa.shared.media.S3Files;
import com.homa.support.infra.persistent.S3MediaStore;
import com.homa.support.usecase.PartyRequestReportPhotoUpload;
import com.homa.support.usecase.SupportExportReportData;
import com.homa.support.usecase.port.in.ReportPhotoUploader;
import com.homa.support.usecase.port.out.MediaStore;
import com.homa.shared.outbox.OutboxPublisher;
import com.homa.shared.outbox.ProcessedMessageStore;
import com.homa.shared.security.SignInTokenVerifier;
import com.homa.support.infra.event.OutboxSupportIEPublisher;
import com.homa.support.infra.event.SupportEventListeners;
import com.homa.support.infra.persistent.JdbcProviderIncidents;
import com.homa.support.infra.persistent.JdbcReports;
import com.homa.support.infra.persistent.JdbcReservationFacts;
import com.homa.support.infra.persistent.JdbcSuspensions;
import com.homa.support.infra.security.SignedInResolver;
import com.homa.support.infra.transport.SupportExceptionHandler;
import com.homa.support.infra.transport.controller.ReportController;
import com.homa.support.infra.transport.controller.SupportController;
import com.homa.support.infra.transport.messaging.ReservationDataAnonymiserSchedule;
import com.homa.support.usecase.AnonymiseExpiredReservationData;
import com.homa.support.usecase.ie.HandleCustomerDataErasedIE;
import com.homa.support.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.support.usecase.port.in.ReservationDataAnonymiser;
import com.homa.support.usecase.PartyAnswerReport;
import com.homa.support.usecase.PartyFileReport;
import com.homa.support.usecase.SupportConfirmNoShow;
import com.homa.support.usecase.SupportLiftSuspension;
import com.homa.support.usecase.SupportResolveReport;
import com.homa.support.usecase.SupportReviewProvider;
import com.homa.support.usecase.SupportSuspendProvider;
import com.homa.support.usecase.ie.HandleReservationEndedIE;
import com.homa.support.usecase.ie.HandleReservationRequestedIE;
import com.homa.support.usecase.port.in.NoShowConfirmer;
import com.homa.support.usecase.port.in.ProviderReviewer;
import com.homa.support.usecase.port.in.ProviderSuspender;
import com.homa.support.usecase.port.in.ReportAnswerer;
import com.homa.support.usecase.port.in.ReportFiler;
import com.homa.support.usecase.port.in.ReportResolver;
import com.homa.support.usecase.port.in.ReservationEndedIEHandler;
import com.homa.support.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.support.usecase.port.in.SuspensionLifter;
import com.homa.support.usecase.port.out.ProviderIncidents;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import com.homa.support.usecase.port.out.SuspensionRepository;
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
 * Wires the Support context: its stores, each usecase behind its {@code port/in} interface inside a transaction, the
 * listeners for the events it consumes, and its REST API. Support is the agents on its own list, which is Provider's list
 * unless {@code homa.support.support-agents} names others.
 */
@Configuration
class SupportConfiguration implements WebMvcConfigurer {

    private final SignedInResolver signedIn;

    SupportConfiguration(SignedInResolver signedIn) {
        this.signedIn = signedIn;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
    }

    @Bean
    static SignedInResolver supportSignedInResolver(
            SignInTokenVerifier verifier,
            @Value("${homa.support.support-agents:${homa.provider.support-agents:}}") List<String> supportAgentEmails) {
        return new SignedInResolver(verifier, new HashSet<>(supportAgentEmails));
    }

    // Stores and events

    @Bean
    ReportRepository reportRepository(JdbcClient jdbc) {
        return new JdbcReports(jdbc);
    }

    @Bean
    ReservationFactsRepository reservationFactsRepository(JdbcClient jdbc) {
        return new JdbcReservationFacts(jdbc);
    }

    @Bean
    SuspensionRepository suspensionRepository(JdbcClient jdbc) {
        return new JdbcSuspensions(jdbc);
    }

    @Bean
    ProviderIncidents providerIncidents(JdbcClient jdbc) {
        return new JdbcProviderIncidents(jdbc);
    }

    @Bean
    SupportIEPublisher supportIEPublisher(OutboxPublisher outbox) {
        return new OutboxSupportIEPublisher(outbox);
    }

    // Usecases

    @Bean
    ReportFiler reportFiler(
            TransactionalUsecases transaction,
            ReservationFactsRepository facts,
            ReportRepository reports,
            SupportIEPublisher publisher,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(ReportFiler.class, new PartyFileReport(facts, reports, publisher, media, clock));
    }

    @Bean
    ReportPhotoUploader reportPhotoUploader(
            TransactionalUsecases transaction, ReservationFactsRepository facts, MediaStore media) {
        return transaction.wrap(ReportPhotoUploader.class, new PartyRequestReportPhotoUpload(facts, media));
    }

    @Bean
    MediaStore supportMediaStore(S3Files files) {
        return new S3MediaStore(files);
    }

    @Bean
    ReportAnswerer reportAnswerer(
            TransactionalUsecases transaction,
            ReportRepository reports,
            ReservationFactsRepository facts,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(ReportAnswerer.class, new PartyAnswerReport(reports, facts, media, clock));
    }

    @Bean
    ReportResolver reportResolver(
            TransactionalUsecases transaction, ReportRepository reports, SupportIEPublisher publisher, Clock clock) {
        return transaction.wrap(ReportResolver.class, new SupportResolveReport(reports, publisher, clock));
    }

    @Bean
    NoShowConfirmer noShowConfirmer(
            TransactionalUsecases transaction,
            ReportRepository reports,
            ReservationFactsRepository facts,
            ProviderIncidents incidents,
            SupportIEPublisher publisher,
            Clock clock) {
        return transaction.wrap(
                NoShowConfirmer.class, new SupportConfirmNoShow(reports, facts, incidents, publisher, clock));
    }

    @Bean
    ProviderReviewer providerReviewer(
            TransactionalUsecases transaction,
            ReservationFactsRepository facts,
            ProviderIncidents incidents,
            SuspensionRepository suspensions) {
        return transaction.wrap(ProviderReviewer.class, new SupportReviewProvider(facts, incidents, suspensions));
    }

    @Bean
    ProviderSuspender providerSuspender(
            TransactionalUsecases transaction,
            ReservationFactsRepository facts,
            SuspensionRepository suspensions,
            SupportIEPublisher publisher,
            Clock clock) {
        return transaction.wrap(ProviderSuspender.class, new SupportSuspendProvider(facts, suspensions, publisher, clock));
    }

    @Bean
    SuspensionLifter suspensionLifter(
            TransactionalUsecases transaction, SuspensionRepository suspensions, SupportIEPublisher publisher, Clock clock) {
        return transaction.wrap(SuspensionLifter.class, new SupportLiftSuspension(suspensions, publisher, clock));
    }

    // Events Support consumes

    @Bean
    ReservationRequestedIEHandler supportReservationRequestedIEHandler(
            TransactionalUsecases transaction, ReservationFactsRepository facts) {
        return transaction.wrap(ReservationRequestedIEHandler.class, new HandleReservationRequestedIE(facts));
    }

    @Bean
    ReservationEndedIEHandler supportReservationEndedIEHandler(
            TransactionalUsecases transaction, ReservationFactsRepository facts, ProviderIncidents incidents) {
        return transaction.wrap(ReservationEndedIEHandler.class, new HandleReservationEndedIE(facts, incidents));
    }

    @Bean
    CustomerDataErasedIEHandler supportCustomerDataErasedIEHandler(
            TransactionalUsecases transaction,
            ReservationFactsRepository facts,
            ReportRepository reports,
            MediaStore media) {
        return transaction.wrap(
                CustomerDataErasedIEHandler.class, new HandleCustomerDataErasedIE(facts, reports, media));
    }

    @Bean
    ReservationDataAnonymiser supportReservationDataAnonymiser(
            TransactionalUsecases transaction,
            ReportRepository reports,
            ReservationFactsRepository facts,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(
                ReservationDataAnonymiser.class, new AnonymiseExpiredReservationData(reports, facts, media, clock));
    }

    @Bean
    ReservationDataAnonymiserSchedule supportReservationDataAnonymiserSchedule(ReservationDataAnonymiser anonymiser) {
        return new ReservationDataAnonymiserSchedule(anonymiser);
    }

    @Bean
    SupportEventListeners supportEventListeners(
            ProcessedMessageStore processed,
            ReservationRequestedIEHandler reservationRequested,
            ReservationEndedIEHandler reservationEnded,
            CustomerDataErasedIEHandler customerDataErased) {
        return new SupportEventListeners(processed, reservationRequested, reservationEnded, customerDataErased);
    }

    // Delivery

    @Bean
    ReportController reportController(ReportFiler filer, ReportAnswerer answerer, ReportPhotoUploader uploader) {
        return new ReportController(filer, answerer, uploader);
    }

    @Bean
    SupportController supportController(
            ReportResolver resolver,
            NoShowConfirmer noShowConfirmer,
            ProviderReviewer reviewer,
            ProviderSuspender suspender,
            SuspensionLifter lifter) {
        return new SupportController(resolver, noShowConfirmer, reviewer, suspender, lifter);
    }

    @Bean
    SupportExceptionHandler supportExceptionHandler() {
        return new SupportExceptionHandler();
    }


    @Bean
    PersonalDataExporter supportPersonalDataExporter(
            TransactionalUsecases transaction,
            ReservationFactsRepository facts,
            ReportRepository reports,
            MediaStore media) {
        return transaction.wrap(PersonalDataExporter.class, new SupportExportReportData(facts, reports, media));
    }
}
