package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.ReadPrivacyNoticeResponse;

/** Anyone reads the privacy notice before they agree to it. */
public interface PrivacyNoticeReader {

    ReadPrivacyNoticeResponse read();
}
