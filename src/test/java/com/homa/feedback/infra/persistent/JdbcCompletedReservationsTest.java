package com.homa.feedback.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.feedback.domain.CompletedReservation;
import com.homa.feedback.domain.CustomerId;
import com.homa.feedback.domain.HomaRating;
import com.homa.feedback.domain.Party;
import com.homa.feedback.domain.ReservationId;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

class JdbcCompletedReservationsTest {

    private static final Instant DONE = Instant.parse("2026-12-12T06:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-12T09:00:00Z");

    private final JdbcCompletedReservations store =
            new JdbcCompletedReservations(JdbcClient.create(PostgresTestDatabase.freshMigratedSchema()));

    private static CompletedReservation completed(String id, String customer) {
        return CompletedReservation.completed(
                new ReservationId(id), new CustomerId(customer), "GOOGLE:" + customer, "GOOGLE:provider", DONE);
    }

    @Test
    @Tag("RATE-1")
    void everyRepositoryRoundTripsItsAggregate() {
        CompletedReservation reservation = completed("reservation-1", "customer-1");
        reservation.rate(Party.CUSTOMER, 4, "Easy to reserve", LATER);
        reservation.rate(Party.PROVIDER, 5, null, LATER.plusSeconds(60));
        store.save(reservation);

        CompletedReservation found = store.find(new ReservationId("reservation-1")).orElseThrow();

        assertThat(found.customerId()).isEqualTo(new CustomerId("customer-1"));
        assertThat(found.customerAccount()).contains("GOOGLE:customer-1");
        assertThat(found.providerAccount()).isEqualTo("GOOGLE:provider");
        assertThat(found.completedAt()).isEqualTo(DONE);
        assertThat(found.ratings())
                .extracting(HomaRating::party, HomaRating::stars, rating -> rating.comment().orElse(null))
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(Party.CUSTOMER, 4, "Easy to reserve"),
                        org.assertj.core.groups.Tuple.tuple(Party.PROVIDER, 5, null));
        assertThat(store.find(new ReservationId("reservation-2"))).isEmpty();
    }

    @Test
    @Tag("RATE-1")
    void aRatingAddedLaterIsKeptAndTheEarlierOneIsNotChanged() {
        CompletedReservation reservation = completed("reservation-1", "customer-1");
        reservation.rate(Party.CUSTOMER, 4, "Easy to reserve", LATER);
        store.save(reservation);

        CompletedReservation again = store.find(new ReservationId("reservation-1")).orElseThrow();
        again.rate(Party.PROVIDER, 5, null, LATER.plusSeconds(60));
        store.save(again);

        assertThat(store.find(new ReservationId("reservation-1")).orElseThrow().ratings()).hasSize(2);
        assertThat(store.ratings()).extracting(HomaRating::party).containsExactly(Party.PROVIDER, Party.CUSTOMER);
    }

    @Test
    @Tag("RATE-1")
    void erasingACustomerIsKeptAndOnlyTheirReservationsAreFound() {
        CompletedReservation first = completed("reservation-1", "customer-1");
        first.rate(Party.CUSTOMER, 2, "The helpers were late", LATER);
        store.save(first);
        store.save(completed("reservation-2", "customer-2"));
        store.save(completed("reservation-3", "customer-1"));

        List<CompletedReservation> ofCustomer = store.findOfCustomer(new CustomerId("customer-1"));
        assertThat(ofCustomer).extracting(reservation -> reservation.id().value())
                .containsExactlyInAnyOrder("reservation-1", "reservation-3");
        ofCustomer.forEach(reservation -> {
            reservation.eraseCustomer();
            store.save(reservation);
        });

        CompletedReservation found = store.find(new ReservationId("reservation-1")).orElseThrow();
        assertThat(found.customerAccount()).isEmpty();
        assertThat(found.ratings()).singleElement().satisfies(rating -> {
            assertThat(rating.stars()).isEqualTo(2);
            assertThat(rating.comment()).isEmpty();
        });
        assertThat(store.find(new ReservationId("reservation-2")).orElseThrow().customerAccount())
                .contains("GOOGLE:customer-2");
    }
}
