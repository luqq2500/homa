package com.homa.feedback.infra.persistent;

import com.homa.feedback.domain.CompletedReservation;
import com.homa.feedback.domain.CustomerId;
import com.homa.feedback.domain.HomaRating;
import com.homa.feedback.domain.Party;
import com.homa.feedback.domain.ReservationId;
import com.homa.feedback.usecase.port.out.CompletedReservationRepository;
import com.homa.shared.persistence.Rows;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The completed reservations and the ratings of Homa, in Postgres. */
public final class JdbcCompletedReservations implements CompletedReservationRepository {

    private final JdbcClient jdbc;

    public JdbcCompletedReservations(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CompletedReservation> find(ReservationId id) {
        return jdbc.sql("SELECT * FROM feedback_completed_reservation WHERE reservation_id = :id")
                .param("id", id.value())
                .query((rs, row) -> toReservation(rs.getString("reservation_id"), rs))
                .optional();
    }

    @Override
    public List<CompletedReservation> findOfCustomer(CustomerId customer) {
        return jdbc.sql("SELECT * FROM feedback_completed_reservation WHERE customer_id = :customer")
                .param("customer", customer.value())
                .query((rs, row) -> toReservation(rs.getString("reservation_id"), rs))
                .list();
    }

    @Override
    public void save(CompletedReservation reservation) {
        jdbc.sql("""
                        INSERT INTO feedback_completed_reservation (reservation_id, customer_id, customer_account,
                                                                    provider_account, completed_at)
                        VALUES (:id, :customer, :customerAccount, :providerAccount, :completedAt)
                        ON CONFLICT (reservation_id) DO UPDATE SET customer_account = EXCLUDED.customer_account""")
                .param("id", reservation.id().value())
                .param("customer", reservation.customerId().value())
                .param("customerAccount", reservation.customerAccount().orElse(null))
                .param("providerAccount", reservation.providerAccount())
                .param("completedAt", Rows.utc(reservation.completedAt()))
                .update();
        for (HomaRating rating : reservation.ratings()) {
            jdbc.sql("""
                            INSERT INTO feedback_homa_rating (reservation_id, party, stars, comment, rated_at)
                            VALUES (:id, :party, :stars, :comment, :ratedAt)
                            ON CONFLICT (reservation_id, party) DO UPDATE SET comment = EXCLUDED.comment""")
                    .param("id", reservation.id().value())
                    .param("party", rating.party().name())
                    .param("stars", rating.stars())
                    .param("comment", rating.comment().orElse(null))
                    .param("ratedAt", Rows.utc(rating.ratedAt()))
                    .update();
        }
    }

    @Override
    public List<HomaRating> ratings() {
        return jdbc.sql("SELECT * FROM feedback_homa_rating ORDER BY rated_at DESC, reservation_id, party")
                .query((rs, row) -> toRating(rs))
                .list();
    }

    private CompletedReservation toReservation(String id, java.sql.ResultSet rs) throws java.sql.SQLException {
        List<HomaRating> ratings = jdbc.sql("SELECT * FROM feedback_homa_rating WHERE reservation_id = :id")
                .param("id", id)
                .query((r, row) -> toRating(r))
                .list();
        return CompletedReservation.restore(
                new ReservationId(id),
                new CustomerId(rs.getString("customer_id")),
                rs.getString("customer_account"),
                rs.getString("provider_account"),
                Rows.instant(rs, "completed_at"),
                ratings);
    }

    private static HomaRating toRating(java.sql.ResultSet rs) throws java.sql.SQLException {
        return HomaRating.restore(
                new ReservationId(rs.getString("reservation_id")),
                Party.valueOf(rs.getString("party")),
                rs.getInt("stars"),
                rs.getString("comment"),
                Rows.instant(rs, "rated_at"));
    }
}
