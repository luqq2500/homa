package com.homa.rating.usecase;

import com.homa.rating.domain.ReservationRatings;
import com.homa.rating.usecase.dto.HomaRatingsRequest;
import com.homa.rating.usecase.dto.HomaRatingsResponse;
import com.homa.rating.usecase.port.in.HomaRatingsViewer;
import com.homa.rating.usecase.port.out.ReservationRatingsRepository;
import java.util.ArrayList;
import java.util.List;

public final class ViewHomaRatings implements HomaRatingsViewer {

    private final ReservationRatingsRepository ratings;

    public ViewHomaRatings(ReservationRatingsRepository ratings) {
        this.ratings = ratings;
    }

    @Override
    public HomaRatingsResponse view(HomaRatingsRequest request) {
        List<HomaRatingsResponse.Rating> all = new ArrayList<>();
        for (ReservationRatings r : ratings.all()) {
            for (ReservationRatings.Side side : ReservationRatings.Side.values()) {
                ReservationRatings.Rating rating = r.ratingOf(side);
                if (rating != null) {
                    all.add(new HomaRatingsResponse.Rating(r.reservationId(), side.name(), rating.stars(), rating.comment(), rating.ratedAt()));
                }
            }
        }
        return new HomaRatingsResponse(all);
    }
}
