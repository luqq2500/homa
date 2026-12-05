package com.homa.reservation.infra.transport.controller;

import com.homa.reservation.usecase.dto.ReadCompletionPhotosRequest;
import com.homa.reservation.usecase.dto.ReadCompletionPhotosResponse;
import com.homa.reservation.usecase.port.in.CompletionPhotoReader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Where Homa Support reads a reservation's after-photos as evidence. Only a Support agent gets through (HANDLE-5). */
@RestController
@RequestMapping("/support/reservations")
public class ReservationEvidenceController {

    private final CompletionPhotoReader reader;

    public ReservationEvidenceController(CompletionPhotoReader reader) {
        this.reader = reader;
    }

    @GetMapping("/{reservationId}/completion-photos")
    public ReadCompletionPhotosResponse read(
            SignedInSupportAgent agent, @PathVariable("reservationId") String reservationId) {
        return reader.read(new ReadCompletionPhotosRequest(reservationId));
    }
}
