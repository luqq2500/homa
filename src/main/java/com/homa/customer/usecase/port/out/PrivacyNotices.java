package com.homa.customer.usecase.port.out;

import com.homa.customer.domain.PrivacyNotice;

/** Where Homa's privacy notice is kept. */
public interface PrivacyNotices {

    /** The notice that goes with the Terms of Service in force. */
    PrivacyNotice current();
}
