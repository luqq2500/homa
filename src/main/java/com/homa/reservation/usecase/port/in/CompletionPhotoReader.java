package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ReadCompletionPhotosRequest;
import com.homa.reservation.usecase.dto.ReadCompletionPhotosResponse;

/** Support reads the after-photos of a reservation as evidence for a report (HANDLE-5). */
public interface CompletionPhotoReader {

    ReadCompletionPhotosResponse read(ReadCompletionPhotosRequest request);
}
