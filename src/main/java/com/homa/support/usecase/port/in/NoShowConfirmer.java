package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.ConfirmNoShowRequest;
import com.homa.support.usecase.dto.ConfirmNoShowResponse;

/** Support confirms the no-show a report is about (REPORT-5, REPORT-7, REPORT-8). */
public interface NoShowConfirmer {

    ConfirmNoShowResponse confirm(ConfirmNoShowRequest request);
}
