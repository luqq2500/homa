package com.homa.customer.infra.persistent;

import com.homa.customer.usecase.port.out.MediaStore;
import com.homa.shared.media.S3Files;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Profile photos in S3, each under {@code customer/<hash of the account>/}. The account a person signed in with is not
 * written into a key, so a key never says whose photo it is.
 */
public final class S3MediaStore implements MediaStore {

    private static final String PREFIX = "customer/";

    private final S3Files files;

    public S3MediaStore(S3Files files) {
        this.files = files;
    }

    @Override
    public Slot slot(String account, String contentType, long sizeBytes) {
        S3Files.Slot slot = files.slot(PREFIX + owner(account), contentType, sizeBytes);
        return new Slot(slot.key(), slot.url(), slot.contentType(), slot.expiresAt());
    }

    @Override
    public boolean holds(String account, String key) {
        return key != null && key.startsWith(PREFIX + owner(account) + "/") && files.exists(key);
    }

    @Override
    public String viewUrl(String key) {
        return files.viewUrl(key);
    }

    @Override
    public void delete(String key) {
        files.delete(key);
    }

    private static String owner(String account) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(account.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
