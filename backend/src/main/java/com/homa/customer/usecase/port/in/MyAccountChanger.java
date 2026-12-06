package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.MyAccountChangeRequest;
import com.homa.customer.usecase.dto.MyAccountChangeResponse;

/** The customer changes their name, photo, phone, address or arrival note in My account; a detail left out stays as it is (CUS-3, CUS-4, CUS-5). */
public interface MyAccountChanger {

    MyAccountChangeResponse change(MyAccountChangeRequest request);
}
