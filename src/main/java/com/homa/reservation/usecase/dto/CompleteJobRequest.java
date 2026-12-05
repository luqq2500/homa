package com.homa.reservation.usecase.dto;

import java.util.List;

/**
 * A provider marks the job Completed, after the job end, with the keys of the after-photos it uploaded (HANDLE-3).
 * {@code account} is the provider's signed-in account.
 */
public record CompleteJobRequest(String account, String reservationId, List<String> afterPhotos) {}
