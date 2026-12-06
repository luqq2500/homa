package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.MyDataRequest;
import com.homa.customer.usecase.dto.MyDataResponse;

/** The customer requests their personal data in the app; the request opens a Support case (CUS-6). */
public interface MyDataRequester {

    MyDataResponse request(MyDataRequest request);
}
