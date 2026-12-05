package com.homa.app;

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
            Clock clock) {
        return transaction.wrap(MessagePoster.class, new PartyPostMessage(chats, customers, providers, clock));
    }

    @Bean
    ChatViewer chatViewer(
            TransactionalUsecases transaction,
            ChatRepository chats,
            CustomerDirectory customers,
            ProviderDirectory providers,
            Clock clock) {
        return transaction.wrap(ChatViewer.class, new PartyViewChat(chats, customers, providers, clock));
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
    ChatEvidenceReader chatEvidenceReader(TransactionalUsecases transaction, ChatRepository chats, Clock clock) {
        return transaction.wrap(ChatEvidenceReader.class, new SupportReadChat(chats, clock));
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
    ChatEventListeners chatEventListeners(
            ProcessedMessageStore processed,
            ReservationRequestedIEHandler reservationRequested,
            ReservationEndedIEHandler reservationEnded,
            CustomerProfileChangedIEHandler customerProfileChanged,
            ProviderTermsChangedIEHandler providerTermsChanged) {
        return new ChatEventListeners(
                processed, reservationRequested, reservationEnded, customerProfileChanged, providerTermsChanged);
    }

    // Delivery

    @Bean
    ChatController chatController(
            EnquiryStarter enquiryStarter, MessagePoster poster, ChatViewer viewer, ChatLister lister) {
        return new ChatController(enquiryStarter, poster, viewer, lister);
    }

    @Bean
    ChatEvidenceController chatEvidenceController(ChatEvidenceReader reader) {
        return new ChatEvidenceController(reader);
    }

    @Bean
    ChatExceptionHandler chatExceptionHandler() {
        return new ChatExceptionHandler();
    }
}
