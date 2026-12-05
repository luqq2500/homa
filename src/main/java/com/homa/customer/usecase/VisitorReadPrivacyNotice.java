package com.homa.customer.usecase;

import com.homa.customer.domain.PrivacyNotice;
import com.homa.customer.usecase.dto.ReadPrivacyNoticeResponse;
import com.homa.customer.usecase.port.in.PrivacyNoticeReader;
import com.homa.customer.usecase.port.out.PrivacyNotices;

/** Anyone reads Homa's privacy notice, in Bahasa Malaysia and in English, before they agree to it. */
public final class VisitorReadPrivacyNotice implements PrivacyNoticeReader {

    private final PrivacyNotices notices;

    public VisitorReadPrivacyNotice(PrivacyNotices notices) {
        this.notices = notices;
    }

    @Override
    public ReadPrivacyNoticeResponse read() {
        PrivacyNotice notice = notices.current();
        return new ReadPrivacyNoticeResponse(notice.version(), notice.malay(), notice.english());
    }
}
