package com.homa.support.infra.persistent;

import com.homa.shared.media.S3Files;
import com.homa.support.usecase.port.out.MediaStore;

/** Support's photos in S3, each under {@code report/<reservation ID>/}. */
public final class S3MediaStore implements MediaStore {

    private static final String PREFIX = "report/";

    private final S3Files files;

    public S3MediaStore(S3Files files) {
        this.files = files;
    }

    @Override
    public Slot slot(String reservationId, String contentType, long sizeBytes) {
        S3Files.Slot slot = files.slot(PREFIX + reservationId, contentType, sizeBytes);
        return new Slot(slot.key(), slot.url(), slot.contentType(), slot.expiresAt());
    }

    @Override
    public boolean holds(String reservationId, String key) {
        return key != null && key.startsWith(PREFIX + reservationId + "/") && files.exists(key);
    }

    @Override
    public String viewUrl(String key) {
        return files.viewUrl(key);
    }

    @Override
    public void delete(String key) {
        files.delete(key);
    }
}
