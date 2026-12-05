package com.homa.reservation.infra.transport.controller;

import com.homa.reservation.usecase.dto.CancelReservationRequest;
import com.homa.reservation.usecase.dto.CancelReservationResponse;
import com.homa.reservation.usecase.dto.ProviderCancelReservationRequest;
import com.homa.reservation.usecase.dto.ProviderCancelReservationResponse;
import com.homa.reservation.usecase.dto.QuoteCancellationRequest;
import com.homa.reservation.usecase.dto.QuoteCancellationResponse;
import com.homa.reservation.usecase.port.in.CancellationQuoter;
import com.homa.reservation.usecase.port.in.ProviderReservationCanceller;
import com.homa.reservation.usecase.port.in.ReservationCanceller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * What a signed-in user does to cancel a Reserved reservation: a customer first sees what it costs right now and then
 * cancels it, and a provider cancels it for free.
 */
@RestController
@RequestMapping("/reservations")
public class ReservationCancellationController {

    private final CancellationQuoter quoter;
    private final ReservationCanceller canceller;
    private final ProviderReservationCanceller providerCanceller;

    public ReservationCancellationController(
            CancellationQuoter quoter, ReservationCanceller canceller, ProviderReservationCanceller providerCanceller) {
        this.quoter = quoter;
        this.canceller = canceller;
        this.providerCanceller = providerCanceller;
    }

    @GetMapping("/{reservationId}/cancellation")
    public QuoteCancellationResponse quote(SignedInUser user, @PathVariable("reservationId") String reservationId) {
        return quoter.quote(new QuoteCancellationRequest(user.account(), reservationId));
    }

    @PostMapping("/{reservationId}/cancel")
    public CancelReservationResponse cancel(SignedInUser user, @PathVariable("reservationId") String reservationId) {
        return canceller.cancel(new CancelReservationRequest(user.account(), reservationId));
    }

    @PostMapping("/{reservationId}/provider-cancel")
    public ProviderCancelReservationResponse providerCancel(
            SignedInUser user, @PathVariable("reservationId") String reservationId) {
        return providerCanceller.cancel(new ProviderCancelReservationRequest(user.account(), reservationId));
    }
}
