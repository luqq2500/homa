package com.homa.customer.infra.persistent;

import com.homa.customer.domain.PrivacyNotice;
import com.homa.customer.usecase.port.out.PrivacyNotices;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Homa's privacy notice, read from the texts the application carries in Bahasa Malaysia and in English. They are
 * published under {@code version}, the version of the Terms of Service they go with.
 */
public final class ClasspathPrivacyNotices implements PrivacyNotices {

    private final PrivacyNotice notice;

    public ClasspathPrivacyNotices(String version) {
        this.notice = new PrivacyNotice(version, text("privacy-notice/ms.txt"), text("privacy-notice/en.txt"));
    }

    @Override
    public PrivacyNotice current() {
        return notice;
    }

    private static String text(String path) {
        try (InputStream in = ClasspathPrivacyNotices.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("The privacy notice text " + path + " is missing");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
