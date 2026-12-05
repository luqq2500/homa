package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.CompleteJobRequest;
import com.homa.reservation.usecase.dto.CompleteJobResponse;

/** A provider marks a job Completed. */
public interface JobCompleter {

    CompleteJobResponse complete(CompleteJobRequest request);
}
