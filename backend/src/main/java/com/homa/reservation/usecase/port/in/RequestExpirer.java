package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.RequestExpiryRequest;
import com.homa.reservation.usecase.dto.RequestExpiryResponse;

/** Expires every request not accepted by its deadline; the customers are refunded in full (RES-15). Runs on a schedule. */
public interface RequestExpirer {

    RequestExpiryResponse expireDue(RequestExpiryRequest request);
}
