package com.homa.provider.infra.persistent;

import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.shared.media.S3Files;

/** The face photos of the people on a team, in S3, each under {@code person/<person ID>/}. */
public final class S3MediaStore implements MediaStore {

    private static final String PREFIX = "person/";

    private final S3Files files;

    public S3MediaStore(S3Files files) {
        this.files = files;
    }

    @Override
    public Slot slot(String personId, String contentType, long sizeBytes) {
        S3Files.Slot slot = files.slot(PREFIX + personId, contentType, sizeBytes);
        return new Slot(slot.key(), slot.url(), slot.contentType(), slot.expiresAt());
    }

    @Override
    public boolean holds(String personId, String key) {
        return key != null && key.startsWith(PREFIX + personId + "/") && files.exists(key);
    }

    @Override
    public void delete(String key) {
        files.delete(key);
    }
}
