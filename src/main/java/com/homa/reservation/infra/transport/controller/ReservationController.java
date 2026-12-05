package com.homa.reservation.infra.transport.controller;

import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.dto.AcceptReservationResponse;
import com.homa.reservation.usecase.dto.DeclineReservationRequest;
import com.homa.reservation.usecase.dto.DeclineReservationResponse;
import com.homa.reservation.usecase.dto.StartCheckoutRequest;
import com.homa.reservation.usecase.dto.StartCheckoutResponse;
import com.homa.reservation.usecase.dto.ViewReservationRequest;
import com.homa.reservation.usecase.dto.ViewReservationResponse;
import com.homa.reservation.usecase.dto.WithdrawReservationRequest;
import com.homa.reservation.usecase.dto.WithdrawReservationResponse;
import com.homa.reservation.usecase.port.in.CheckoutStarter;
import com.homa.reservation.usecase.port.in.ReservationAcceptor;
import com.homa.reservation.usecase.port.in.ReservationDecliner;
import com.homa.reservation.usecase.port.in.ReservationViewer;
import com.homa.reservation.usecase.port.in.ReservationWithdrawer;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What a signed-in user does with reservations: a customer starts a checkout and withdraws, a provider accepts or declines. */
@RestController
@RequestMapping("/reservations")
public class ReservationController {

    public record CheckoutBody(
            String providerId, Set<String> jobs, LocalDate date, LocalTime startTime, long minutes, int helpers) {}

    private final CheckoutStarter checkoutStarter;
    private final ReservationViewer viewer;
    private final ReservationAcceptor acceptor;
    private final ReservationDecliner decliner;
    private final ReservationWithdrawer withdrawer;

    public ReservationController(
            CheckoutStarter checkoutStarter,
            ReservationViewer viewer,
            ReservationAcceptor acceptor,
            ReservationDecliner decliner,
            ReservationWithdrawer withdrawer) {
        this.checkoutStarter = checkoutStarter;
        this.viewer = viewer;
        this.acceptor = acceptor;
        this.decliner = decliner;
        this.withdrawer = withdrawer;
    }

    @PostMapping("/checkouts")
    @ResponseStatus(HttpStatus.CREATED)
    public StartCheckoutResponse startCheckout(SignedInUser user, @RequestBody CheckoutBody body) {
        return checkoutStarter.startCheckout(new StartCheckoutRequest(
                user.account(),
                body.providerId(),
                body.jobs(),
                body.date(),
                body.startTime(),
                body.minutes(),
                body.helpers()));
    }

    @GetMapping("/{reservationId}")
    public ViewReservationResponse view(SignedInUser user, @PathVariable("reservationId") String reservationId) {
        return viewer.view(new ViewReservationRequest(user.account(), reservationId));
    }

    @PostMapping("/{reservationId}/accept")
    public AcceptReservationResponse accept(SignedInUser user, @PathVariable("reservationId") String reservationId) {
        return acceptor.accept(new AcceptReservationRequest(user.account(), reservationId));
    }

    @PostMapping("/{reservationId}/decline")
    public DeclineReservationResponse decline(SignedInUser user, @PathVariable("reservationId") String reservationId) {
        return decliner.decline(new DeclineReservationRequest(user.account(), reservationId));
    }

    @PostMapping("/{reservationId}/withdraw")
    public WithdrawReservationResponse withdraw(SignedInUser user, @PathVariable("reservationId") String reservationId) {
        return withdrawer.withdraw(new WithdrawReservationRequest(user.account(), reservationId));
    }
}
