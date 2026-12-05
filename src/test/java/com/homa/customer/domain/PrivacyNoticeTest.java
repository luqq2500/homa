package com.homa.customer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class PrivacyNoticeTest {

    @Test
    void privacyNoticeExistsInMalayAndEnglish() {
        PrivacyNotice notice = new PrivacyNotice("2026-12", "Notis Privasi Homa", "Homa Privacy Notice");

        assertThat(notice.version()).isEqualTo("2026-12");
        assertThat(notice.malay()).isEqualTo("Notis Privasi Homa");
        assertThat(notice.english()).isEqualTo("Homa Privacy Notice");
    }

    @Test
    void aPrivacyNoticeNeedsItsVersionAndBothLanguages() {
        for (String missing : new String[] {null, "", " "}) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new PrivacyNotice(missing, "Notis", "Notice"))
                    .withMessage("The privacy notice version is required");
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new PrivacyNotice("2026-12", missing, "Notice"))
                    .withMessage("The privacy notice in Bahasa Malaysia is required");
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new PrivacyNotice("2026-12", "Notis", missing))
                    .withMessage("The privacy notice in English is required");
        }
    }
}
