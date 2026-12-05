package com.homa.feedback.usecase;

import static com.homa.feedback.usecase.FeedbackWorld.CUSTOMER;
import static com.homa.feedback.usecase.FeedbackWorld.CUSTOMER_ID;
import static com.homa.feedback.usecase.FeedbackWorld.PROVIDER;
import static com.homa.feedback.usecase.FeedbackWorld.RESERVATION;
import static com.homa.testsupport.Exported.list;
import static org.assertj.core.api.Assertions.assertThat;

import com.homa.feedback.usecase.dto.ExportPersonalDataRequest;
import com.homa.feedback.usecase.dto.RateHomaRequest;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What Feedback tells Support when a customer asks for their personal data. */
class SupportExportFeedbackDataTest {

    private final FeedbackWorld world = new FeedbackWorld();
    private final SupportExportFeedbackData export = new SupportExportFeedbackData(world.reservations);

    @Test
    void theRatingsTheCustomerGaveAreExportedWithTheirComment() {
        world.theJobIsMarkedCompleted(RESERVATION);
        world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 4, "Easy to reserve"));

        Map<String, Object> data = export.export(new ExportPersonalDataRequest(CUSTOMER_ID)).data();

        assertThat(data).containsOnlyKeys("ratings");
        assertThat(list(data.get("ratings"))).singleElement().satisfies(rating -> {
            assertThat(rating)
                    .containsEntry("reservationId", RESERVATION)
                    .containsEntry("stars", 4)
                    .containsEntry("comment", "Easy to reserve")
                    .containsEntry("ratedAt", world.clock.instant().toString());
        });
    }

    @Test
    void aRatingWithoutACommentHasNone() {
        world.theJobIsMarkedCompleted(RESERVATION);
        world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 5, null));

        Map<String, Object> data = export.export(new ExportPersonalDataRequest(CUSTOMER_ID)).data();

        assertThat(list(data.get("ratings"))).singleElement().satisfies(rating -> {
            assertThat(rating).containsEntry("comment", null);
        });
    }

    @Test
    void theProvidersRatingIsNotPartOfTheCustomersData() {
        world.theJobIsMarkedCompleted(RESERVATION);
        world.rate.rate(new RateHomaRequest(PROVIDER, RESERVATION, 2, "Slow"));

        Map<String, Object> data = export.export(new ExportPersonalDataRequest(CUSTOMER_ID)).data();

        assertThat(list(data.get("ratings"))).isEmpty();
    }

    @Test
    void anotherCustomersRatingsAreNotIncluded() {
        world.theJobIsMarkedCompleted(RESERVATION);
        world.rate.rate(new RateHomaRequest(CUSTOMER, RESERVATION, 4, null));

        Map<String, Object> data = export.export(new ExportPersonalDataRequest("customer-9")).data();

        assertThat(list(data.get("ratings"))).isEmpty();
    }
}
