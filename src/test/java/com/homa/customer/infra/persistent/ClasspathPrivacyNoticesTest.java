package com.homa.customer.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.customer.domain.PrivacyNotice;
import org.junit.jupiter.api.Test;

/** The privacy notice the application carries is there in Bahasa Malaysia and in English, under the Terms' version. */
class ClasspathPrivacyNoticesTest {

    @Test
    void theNoticeIsInMalayAndEnglishUnderTheGivenVersion() {
        PrivacyNotice notice = new ClasspathPrivacyNotices("2026-12").current();

        assertThat(notice.version()).isEqualTo("2026-12");
        assertThat(notice.malay()).contains("Notis Privasi Homa").contains("Hak anda");
        assertThat(notice.english()).contains("Homa Privacy Notice").contains("Your rights");
    }

    @Test
    void theNoticeSaysHowLongHomaKeepsWhat() {
        PrivacyNotice notice = new ClasspathPrivacyNotices("2026-12").current();

        assertThat(notice.english()).contains("12 months").contains("7 years").contains("21 days");
        assertThat(notice.malay()).contains("12 bulan").contains("7 tahun").contains("21 hari");
    }
}
