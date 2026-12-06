package com.homa.app;

import com.homa.chat.usecase.port.in.PersonalDataExporter;
import com.homa.chat.infra.persistent.S3MediaStore;
import com.homa.chat.usecase.PartyRequestChatPhotoUpload;
import com.homa.chat.usecase.SupportExportChatData;
import com.homa.chat.usecase.port.in.ChatPhotoUploader;
import com.homa.chat.usecase.port.out.MediaStore;
import com.homa.shared.media.S3Files;
import com.homa.chat.infra.event.ChatEventListeners;
import com.homa.chat.infra.persistent.JdbcChats;
import com.homa.chat.infra.persistent.JdbcCustomerDirectory;
import com.homa.chat.infra.persistent.JdbcProviderDirectory;
import com.homa.chat.infra.security.SignedInResolver;
import com.homa.chat.infra.transport.ChatExceptionHandler;
import com.homa.chat.infra.transport.controller.ChatController;
import com.homa.chat.infra.transport.controller.ChatEvidenceController;
import com.homa.chat.usecase.CustomerStartEnquiry;
import com.homa.chat.usecase.PartyListChats;
import com.homa.chat.usecase.PartyPostMessage;
import com.homa.chat.usecase.PartyViewChat;
import com.homa.chat.usecase.SupportReadChat;
import com.homa.chat.usecase.ie.HandleCustomerProfileChangedIE;
import com.homa.chat.usecase.ie.HandleProviderTermsChangedIE;
import com.homa.chat.usecase.ie.HandleReservationEndedIE;
import com.homa.chat.usecase.ie.HandleReservationRequestedIE;
import com.homa.chat.infra.persistent.JdbcOpenReports;
import com.homa.chat.infra.transport.messaging.ReservationDataAnonymiserSchedule;
import com.homa.chat.usecase.AnonymiseExpiredReservationData;
import com.homa.chat.usecase.ie.HandleCustomerDataErasedIE;
import com.homa.chat.usecase.ie.HandleReportOpenedIE;
import com.homa.chat.usecase.ie.HandleReportResolvedIE;
import com.homa.chat.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.chat.usecase.port.in.ReportOpenedIEHandler;
import com.homa.chat.usecase.port.in.ReportResolvedIEHandler;
import com.homa.chat.usecase.port.in.ReservationDataAnonymiser;
import com.homa.chat.usecase.port.out.OpenReports;
import com.homa.chat.usecase.port.in.ChatEvidenceReader;
import com.homa.chat.usecase.port.in.ChatLister;
import com.homa.chat.usecase.port.in.ChatViewer;
import com.homa.chat.usecase.port.in.CustomerProfileChangedIEHandler;
import com.homa.chat.usecase.port.in.EnquiryStarter;
import com.homa.chat.usecase.port.in.MessagePoster;
import com.homa.chat.usecase.port.in.ProviderTermsChangedIEHandler;
import com.homa.chat.usecase.port.in.ReservationEndedIEHandler;
import com.homa.chat.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import com.homa.chat.usecase.port.out.ProviderDirectory;
import com.homa.shared.outbox.ProcessedMessageStore;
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
 * Wires the Chat context: its stores, each usecase behind its {@code port/in} interface inside a transaction, the
 * listeners for the events it consumes, and its REST API. Support reads chats as the agents on its own list say, which is
 * Provider's list unless {@code homa.chat.support-agents} names others.
 */
@Configuration
class ChatConfiguration implements WebMvcConfigurer {

    private final SignedInResolver signedIn;

    ChatConfiguration(SignedInResolver signedIn) {
        this.signedIn = signedIn;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
    }

    @Bean
    static SignedInResolver chatSignedInResolver(
            SignInTokenVerifier verifier,
            @Value("${homa.chat.support-agents:${homa.provider.support-agents:}}") List<String> supportAgentEmails) {
        return new SignedInResolver(verifier, new HashSet<>(supportAgentEmails));
    }

    // Stores

    @Bean
    ChatRepository chatRepository(JdbcClient jdbc) {
        return new JdbcChats(jdbc);
    }

    @Bean
    CustomerDirectory chatCustomerDirectory(JdbcClient jdbc) {
        return new JdbcCustomerDirectory(jdbc);
    }

    @Bean
    ProviderDirectory chatProviderDirectory(JdbcClient jdbc) {
        return new JdbcProviderDirectory(jdbc);
    }

    // Usecases

    @Bean
    EnquiryStarter enquiryStarter(
            TransactionalUsecases transaction,
            ChatRepository chats,
            CustomerDirectory customers,
            ProviderDirectory providers,
            Clock clock) {
        return transaction.wrap(EnquiryStarter.class, new CustomerStartEnquiry(chats, customers, providers, clock));
    }

    @Bean
    MessagePoster messagePoster(
            TransactionalUsecases transaction,
            ChatRepository chats,
            CustomerDirectory customers,
            ProviderDirectory providers,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(MessagePoster.class, new PartyPostMessage(chats, customers, providers, media, clock));
    }

    @Bean
    ChatPhotoUploader chatPhotoUploader(
            TransactionalUsecases transaction,
            ChatRepository chats,
            CustomerDirectory customers,
            ProviderDirectory providers,
            MediaStore media) {
        return transaction.wrap(
                ChatPhotoUploader.class, new PartyRequestChatPhotoUpload(chats, customers, providers, media));
    }

    @Bean
    MediaStore chatMediaStore(S3Files files) {
        return new S3MediaStore(files);
    }

    @Bean
    ChatViewer chatViewer(
            TransactionalUsecases transaction,
            ChatRepository chats,
            CustomerDirectory customers,
            ProviderDirectory providers,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(ChatViewer.class, new PartyViewChat(chats, customers, providers, media, clock));
    }

    @Bean
    ChatLister chatLister(
            TransactionalUsecases transaction,
            ChatRepository chats,
            CustomerDirectory customers,
            ProviderDirectory providers,
            Clock clock) {
        return transaction.wrap(ChatLister.class, new PartyListChats(chats, customers, providers, clock));
    }

    @Bean
    ChatEvidenceReader chatEvidenceReader(
            TransactionalUsecases transaction, ChatRepository chats, MediaStore media, Clock clock) {
        return transaction.wrap(ChatEvidenceReader.class, new SupportReadChat(chats, media, clock));
    }

    @Bean
    ReservationRequestedIEHandler chatReservationRequestedIEHandler(
            TransactionalUsecases transaction, ChatRepository chats) {
        return transaction.wrap(ReservationRequestedIEHandler.class, new HandleReservationRequestedIE(chats));
    }

    @Bean
    ReservationEndedIEHandler chatReservationEndedIEHandler(TransactionalUsecases transaction, ChatRepository chats) {
        return transaction.wrap(ReservationEndedIEHandler.class, new HandleReservationEndedIE(chats));
    }

    @Bean
    CustomerProfileChangedIEHandler chatCustomerProfileChangedIEHandler(
            TransactionalUsecases transaction, CustomerDirectory customers) {
        return transaction.wrap(CustomerProfileChangedIEHandler.class, new HandleCustomerProfileChangedIE(customers));
    }

    @Bean
    ProviderTermsChangedIEHandler chatProviderTermsChangedIEHandler(
            TransactionalUsecases transaction, ProviderDirectory providers) {
        return transaction.wrap(ProviderTermsChangedIEHandler.class, new HandleProviderTermsChangedIE(providers));
    }

    @Bean
    OpenReports chatOpenReports(JdbcClient jdbc) {
        return new JdbcOpenReports(jdbc);
    }

    @Bean
    ReportOpenedIEHandler chatReportOpenedIEHandler(TransactionalUsecases transaction, OpenReports openReports) {
        return transaction.wrap(ReportOpenedIEHandler.class, new HandleReportOpenedIE(openReports));
    }

    @Bean
    ReportResolvedIEHandler chatReportResolvedIEHandler(TransactionalUsecases transaction, OpenReports openReports) {
        return transaction.wrap(ReportResolvedIEHandler.class, new HandleReportResolvedIE(openReports));
    }

    @Bean
    CustomerDataErasedIEHandler chatCustomerDataErasedIEHandler(
            TransactionalUsecases transaction,
            ChatRepository chats,
            CustomerDirectory customers,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(
                CustomerDataErasedIEHandler.class, new HandleCustomerDataErasedIE(chats, customers, media, clock));
    }

    @Bean
    ReservationDataAnonymiser chatReservationDataAnonymiser(
            TransactionalUsecases transaction,
            ChatRepository chats,
            OpenReports openReports,
            MediaStore media,
            Clock clock) {
        return transaction.wrap(
                ReservationDataAnonymiser.class, new AnonymiseExpiredReservationData(chats, openReports, media, clock));
    }

    @Bean
    ReservationDataAnonymiserSchedule chatReservationDataAnonymiserSchedule(ReservationDataAnonymiser anonymiser) {
        return new ReservationDataAnonymiserSchedule(anonymiser);
    }

    @Bean
    ChatEventListeners chatEventListeners(
            ProcessedMessageStore processed,
            ReservationRequestedIEHandler reservationRequested,
            ReservationEndedIEHandler reservationEnded,
            CustomerProfileChangedIEHandler customerProfileChanged,
            ProviderTermsChangedIEHandler providerTermsChanged,
            ReportOpenedIEHandler reportOpened,
            ReportResolvedIEHandler reportResolved,
            CustomerDataErasedIEHandler customerDataErased) {
        return new ChatEventListeners(
                processed,
                reservationRequested,
                reservationEnded,
                customerProfileChanged,
                providerTermsChanged,
                reportOpened,
                reportResolved,
                customerDataErased);
    }

    // Delivery

    @Bean
    ChatController chatController(
            EnquiryStarter enquiryStarter,
            MessagePoster poster,
            ChatViewer viewer,
            ChatLister lister,
            ChatPhotoUploader uploader) {
        return new ChatController(enquiryStarter, poster, viewer, lister, uploader);
    }

    @Bean
    ChatEvidenceController chatEvidenceController(ChatEvidenceReader reader) {
        return new ChatEvidenceController(reader);
    }

    @Bean
    ChatExceptionHandler chatExceptionHandler() {
        return new ChatExceptionHandler();
    }


    @Bean
    PersonalDataExporter chatPersonalDataExporter(
            TransactionalUsecases transaction, ChatRepository chats, MediaStore media) {
        return transaction.wrap(PersonalDataExporter.class, new SupportExportChatData(chats, media));
    }
}
