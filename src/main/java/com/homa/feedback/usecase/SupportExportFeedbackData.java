package com.homa.feedback.usecase;

import com.homa.feedback.domain.CompletedReservation;
import com.homa.feedback.domain.CustomerId;
import com.homa.feedback.domain.HomaRating;
import com.homa.feedback.domain.Party;
import com.homa.feedback.usecase.dto.ExportPersonalDataRequest;
import com.homa.feedback.usecase.dto.ExportPersonalDataResponse;
import com.homa.feedback.usecase.port.in.PersonalDataExporter;
import com.homa.feedback.usecase.port.out.CompletedReservationRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Support collects what Feedback holds about a customer: the ratings of Homa they gave, with their comments. */
public final class SupportExportFeedbackData implements PersonalDataExporter {

    private final CompletedReservationRepository reservations;

    public SupportExportFeedbackData(CompletedReservationRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public ExportPersonalDataResponse export(ExportPersonalDataRequest request) {
        List<Map<String, Object>> ratings = new ArrayList<>();
        for (CompletedReservation reservation : reservations.findOfCustomer(new CustomerId(request.customerId()))) {
            for (HomaRating rating : reservation.ratings()) {
                if (rating.party() == Party.CUSTOMER) {
                    Map<String, Object> given = new LinkedHashMap<>();
                    given.put("reservationId", rating.reservationId().value());
                    given.put("stars", rating.stars());
                    given.put("comment", rating.comment().orElse(null));
                    given.put("ratedAt", rating.ratedAt().toString());
                    ratings.add(given);
                }
            }
        }
        return new ExportPersonalDataResponse(Map.of("ratings", ratings));
    }
}
