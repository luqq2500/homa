package com.homa.reservation.infra.transport.controller;

import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.dto.AcceptReservationResponse;
import com.homa.reservation.usecase.dto.CompleteJobRequest;
import com.homa.reservation.usecase.dto.CompleteJobResponse;
import com.homa.reservation.usecase.dto.DeclineReservationRequest;
import com.homa.reservation.usecase.dto.DeclineReservationResponse;
import com.homa.reservation.usecase.dto.StartCheckoutRequest;
import com.homa.reservation.usecase.dto.StartCheckoutResponse;
import com.homa.reservation.usecase.dto.ViewReservationRequest;
import com.homa.reservation.usecase.dto.ViewReservationResponse;
import com.homa.reservation.usecase.dto.WithdrawReservationRequest;
import com.homa.reservation.usecase.dto.WithdrawReservationResponse;
import com.homa.reservation.usecase.dto.RequestAfterPhotoUploadRequest;
import com.homa.reservation.usecase.dto.RequestAfterPhotoUploadResponse;
import com.homa.reservation.usecase.port.in.AfterPhotoUploader;
import com.homa.reservation.usecase.port.in.CheckoutStarter;
import com.homa.reservation.usecase.port.in.JobCompleter;
import com.homa.reservation.usecase.port.in.ReservationAcceptor;
import com.homa.reservation.usecase.port.in.ReservationDecliner;
import com.homa.reservation.usecase.port.in.ReservationViewer;
import com.homa.reservation.usecase.port.in.ReservationWithdrawer;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What a signed-in user does with reservations: a customer starts a checkout and withdraws, a provider accepts, declines or completes. */
@RestController
@RequestMapping("/reservations")
public class ReservationController {

    public record CheckoutBody(
            String providerId, Set<String> jobs, LocalDate date, LocalTime startTime, long minutes, int helpers) {}

    public record CompletionBody(List<String> afterPhotos) {}

    public record PhotoUploadBody(String contentType, long sizeBytes) {}

    private final CheckoutStarter checkoutStarter;
    private final ReservationViewer viewer;
    private final ReservationAcceptor acceptor;
    private final ReservationDecliner decliner;
    private final ReservationWithdrawer withdrawer;
    private final JobCompleter completer;
    private final AfterPhotoUploader uploader;

    public ReservationController(
            CheckoutStarter checkoutStarter,
            ReservationViewer viewer,
            ReservationAcceptor acceptor,
            ReservationDecliner decliner,
            ReservationWithdrawer withdrawer,
            JobCompleter completer,
            AfterPhotoUploader uploader) {
        this.checkoutStarter = checkoutStarter;
        this.viewer = viewer;
        this.acceptor = acceptor;
        this.decliner = decliner;
        this.withdrawer = withdrawer;
        this.completer = completer;
        this.uploader = uploader;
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

    @PostMapping("/{reservationId}/after-photos")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestAfterPhotoUploadResponse requestPhotoUpload(
            SignedInUser user, @PathVariable("reservationId") String reservationId, @RequestBody PhotoUploadBody body) {
        return uploader.requestUpload(
                new RequestAfterPhotoUploadRequest(user.account(), reservationId, body.contentType(), body.sizeBytes()));
    }

    @PostMapping("/{reservationId}/complete")
    public CompleteJobResponse complete(
            SignedInUser user, @PathVariable("reservationId") String reservationId, @RequestBody CompletionBody body) {
        return completer.complete(new CompleteJobRequest(user.account(), reservationId, body.afterPhotos()));
    }
}
