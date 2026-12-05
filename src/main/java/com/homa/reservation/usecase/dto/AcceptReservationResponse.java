package com.homa.reservation.usecase.dto;

/** The reservation after it was accepted: its status, which is Reserved. */
public record AcceptReservationResponse(String status) {}
