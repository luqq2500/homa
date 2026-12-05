package com.homa.app;

import com.homa.feedback.usecase.port.in.PersonalDataExporter;
import com.homa.feedback.usecase.SupportExportFeedbackData;
import com.homa.feedback.infra.event.FeedbackEventListeners;
import com.homa.feedback.infra.persistent.JdbcCompletedReservations;
import com.homa.feedback.infra.security.SignedInResolver;
import com.homa.feedback.infra.transport.FeedbackExceptionHandler;
import com.homa.feedback.infra.transport.controller.FeedbackController;
import com.homa.feedback.usecase.PartyRateHoma;
import com.homa.feedback.usecase.StaffReadHomaRatings;
import com.homa.feedback.usecase.ie.HandleCustomerDataErasedIE;
import com.homa.feedback.usecase.ie.HandleReservationCompletedIE;
import com.homa.feedback.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.feedback.usecase.port.in.HomaRater;
import com.homa.feedback.usecase.port.in.HomaRatingReader;
import com.homa.feedback.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.feedback.usecase.port.out.CompletedReservationRepository;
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
 * Wires the Feedback context: its store, each usecase behind its {@code port/in} interface inside a transaction, the
 * listeners for the events it consumes, and its REST API. Homa's staff are the emails on its own list, which is
 * Provider's list unless {@code homa.feedback.support-agents} names others.
 */
@Configuration
class FeedbackConfiguration implements WebMvcConfigurer {

    private final SignedInResolver signedIn;

    FeedbackConfiguration(SignedInResolver signedIn) {
        this.signedIn = signedIn;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(signedIn);
    }

    @Bean
    static SignedInResolver feedbackSignedInResolver(
            SignInTokenVerifier verifier,
            @Value("${homa.feedback.support-agents:${homa.provider.support-agents:}}") List<String> staffEmails) {
        return new SignedInResolver(verifier, new HashSet<>(staffEmails));
    }

    @Bean
    CompletedReservationRepository completedReservationRepository(JdbcClient jdbc) {
        return new JdbcCompletedReservations(jdbc);
    }

    @Bean
    HomaRater homaRater(TransactionalUsecases transaction, CompletedReservationRepository reservations, Clock clock) {
        return transaction.wrap(HomaRater.class, new PartyRateHoma(reservations, clock));
    }

    @Bean
    HomaRatingReader homaRatingReader(TransactionalUsecases transaction, CompletedReservationRepository reservations) {
        return transaction.wrap(HomaRatingReader.class, new StaffReadHomaRatings(reservations));
    }

    @Bean
    ReservationCompletedIEHandler feedbackReservationCompletedIEHandler(
            TransactionalUsecases transaction, CompletedReservationRepository reservations) {
        return transaction.wrap(ReservationCompletedIEHandler.class, new HandleReservationCompletedIE(reservations));
    }

    @Bean
    CustomerDataErasedIEHandler feedbackCustomerDataErasedIEHandler(
            TransactionalUsecases transaction, CompletedReservationRepository reservations) {
        return transaction.wrap(CustomerDataErasedIEHandler.class, new HandleCustomerDataErasedIE(reservations));
    }

    @Bean
    FeedbackEventListeners feedbackEventListeners(
            ProcessedMessageStore processed,
            ReservationCompletedIEHandler reservationCompleted,
            CustomerDataErasedIEHandler customerDataErased) {
        return new FeedbackEventListeners(processed, reservationCompleted, customerDataErased);
    }

    @Bean
    FeedbackController feedbackController(HomaRater rater, HomaRatingReader reader) {
        return new FeedbackController(rater, reader);
    }

    @Bean
    FeedbackExceptionHandler feedbackExceptionHandler() {
        return new FeedbackExceptionHandler();
    }


    @Bean
    PersonalDataExporter feedbackPersonalDataExporter(
            TransactionalUsecases transaction, CompletedReservationRepository reservations) {
        return transaction.wrap(PersonalDataExporter.class, new SupportExportFeedbackData(reservations));
    }
}
