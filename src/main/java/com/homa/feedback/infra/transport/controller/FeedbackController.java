package com.homa.feedback.infra.transport.controller;

import com.homa.feedback.usecase.dto.HomaRatingsResponse;
import com.homa.feedback.usecase.dto.RateHomaRequest;
import com.homa.feedback.usecase.dto.RateHomaResponse;
import com.homa.feedback.usecase.port.in.HomaRater;
import com.homa.feedback.usecase.port.in.HomaRatingReader;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * What a signed-in customer or provider does to rate Homa after a Completed reservation, and what Homa's staff read. No
 * route lets a party read a rating, so Kemas Home never sees what a customer thinks of Homa (RATE-2).
 */
@RestController
public class FeedbackController {

    public record RatingBody(int stars, String comment) {}

    private final HomaRater rater;
    private final HomaRatingReader reader;

    public FeedbackController(HomaRater rater, HomaRatingReader reader) {
        this.rater = rater;
        this.reader = reader;
    }

    @PostMapping("/reservations/{reservationId}/homa-rating")
    @ResponseStatus(HttpStatus.CREATED)
    public RateHomaResponse rate(
            SignedInUser user, @PathVariable("reservationId") String reservationId, @RequestBody RatingBody body) {
        return rater.rate(new RateHomaRequest(user.account(), reservationId, body.stars(), body.comment()));
    }

    @GetMapping("/support/homa-ratings")
    public HomaRatingsResponse read(SignedInStaff staff) {
        return reader.read();
    }
}
