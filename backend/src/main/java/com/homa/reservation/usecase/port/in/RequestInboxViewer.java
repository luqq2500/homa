package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.RequestInboxRequest;
import com.homa.reservation.usecase.dto.RequestInboxResponse;

/** The provider's Requested reservations, soonest acceptance deadline first (RES-30). */
public interface RequestInboxViewer {

    RequestInboxResponse view(RequestInboxRequest request);
}
