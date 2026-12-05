package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.LiftSuspensionRequest;
import com.homa.support.usecase.dto.LiftSuspensionResponse;

/** Support lifts a provider's suspension (REPORT-10). */
public interface SuspensionLifter {

    LiftSuspensionResponse lift(LiftSuspensionRequest request);
}
