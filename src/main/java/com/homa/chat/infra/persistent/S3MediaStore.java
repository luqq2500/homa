package com.homa.chat.infra.persistent;

import com.homa.chat.usecase.port.out.MediaStore;
import com.homa.shared.media.S3Files;

/** Chat's photos in S3, each under {@code chat/<chat ID>/}. */
public final class S3MediaStore implements MediaStore {

    private static final String PREFIX = "chat/";

    private final S3Files files;

    public S3MediaStore(S3Files files) {
        this.files = files;
    }

    @Override
    public Slot slot(String chatId, String contentType, long sizeBytes) {
        S3Files.Slot slot = files.slot(PREFIX + chatId, contentType, sizeBytes);
        return new Slot(slot.key(), slot.url(), slot.contentType(), slot.expiresAt());
    }

    @Override
    public boolean holds(String chatId, String key) {
        return key != null && key.startsWith(PREFIX + chatId + "/") && files.exists(key);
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
