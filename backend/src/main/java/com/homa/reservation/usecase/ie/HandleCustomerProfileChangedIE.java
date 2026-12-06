package com.homa.reservation.usecase.ie;

import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.usecase.port.in.CustomerProfileChangedIEHandler;
import com.homa.reservation.usecase.port.out.CustomerProfiles;

/** Only checkout reads the profile; reservations already made keep the address they were made with (CUS-5, RES-8). The phone is not kept. */
public final class HandleCustomerProfileChangedIE implements CustomerProfileChangedIEHandler {

    private final CustomerProfiles profiles;

    public HandleCustomerProfileChangedIE(CustomerProfiles profiles) {
        this.profiles = profiles;
    }

    @Override
    public void handle(CustomerProfileChangedIE event) {
        profiles.save(new CustomerProfile(event.customerId(), event.name(), event.address(), event.city(), event.arrivalNote(), event.phoneVerified()));
    }
}
