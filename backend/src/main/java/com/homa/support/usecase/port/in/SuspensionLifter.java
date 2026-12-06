package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.SuspensionLiftRequest;
import com.homa.support.usecase.dto.SuspensionLiftResponse;

/** Support lifts a suspension at any time; the provider can be reserved again at once (RPT-12, SUP-6). */
public interface SuspensionLifter {

    SuspensionLiftResponse lift(SuspensionLiftRequest request);
}
