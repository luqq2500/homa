package com.homa.provider.infra.persistent;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts a secret before it is stored, and hashes it so the same secret can be found again without being read.
 * One master key, set from outside, gives both keys. The encryption is AES-GCM with a fresh nonce each time, so the
 * same secret never encrypts to the same text, and a changed text is refused.
 */
public final class SecretBox {

    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec encryptionKey;
    private final SecretKeySpec lookupKey;
    private final SecureRandom random = new SecureRandom();

    /** {@code masterKey} is Base64 and holds at least 32 bytes. */
    public SecretBox(String masterKey) {
        byte[] master = Base64.getDecoder().decode(masterKey);
        if (master.length < 32) {
            throw new IllegalArgumentException("The master key needs at least 32 bytes");
        }
        this.encryptionKey = new SecretKeySpec(derive(master, "homa-encrypt"), "AES");
        this.lookupKey = new SecretKeySpec(derive(master, "homa-lookup"), "HmacSHA256");
    }

    public String encrypt(String secret) {
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] encrypted = cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8));
            byte[] joined = Arrays.copyOf(nonce, NONCE_BYTES + encrypted.length);
            System.arraycopy(encrypted, 0, joined, NONCE_BYTES, encrypted.length);
            return Base64.getEncoder().encodeToString(joined);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt", e);
        }
    }

    public String decrypt(String encrypted) {
        try {
            byte[] joined = Base64.getDecoder().decode(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_BITS, joined, 0, NONCE_BYTES));
            return new String(cipher.doFinal(joined, NONCE_BYTES, joined.length - NONCE_BYTES), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not decrypt: the text was changed or the key is wrong", e);
        }
    }

    /** The same secret always gives the same hash. */
    public String lookupHash(String secret) {
        return HexFormat.of().formatHex(hmac(lookupKey, secret.getBytes(StandardCharsets.UTF_8)));
    }

    private static byte[] derive(byte[] master, String purpose) {
        return hmac(new SecretKeySpec(master, "HmacSHA256"), purpose.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] hmac(SecretKeySpec key, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not hash", e);
        }
    }
}
