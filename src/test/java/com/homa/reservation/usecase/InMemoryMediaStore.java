package com.homa.reservation.usecase;

import com.homa.reservation.usecase.port.out.MediaStore;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

/** Photos kept in memory: a file exists once a test has uploaded it, and only under the reservation it was uploaded for. */
final class InMemoryMediaStore implements MediaStore {

    static final Instant SLOT_EXPIRES = Instant.parse("2030-01-01T00:10:00Z");

    private final Set<String> files = new LinkedHashSet<>();
    private int slots;

    @Override
    public Slot slot(String reservationId, String contentType, long sizeBytes) {
        if (!contentType.startsWith("image/")) {
            throw new IllegalArgumentException("A photo is a JPEG, PNG, WebP or HEIC image");
        }
        slots++;
        String key = "reservation/" + reservationId + "/photo-" + slots;
        return new Slot(key, "https://files.example/upload/" + key, contentType, SLOT_EXPIRES);
    }

    @Override
    public boolean holds(String reservationId, String key) {
        return key.startsWith("reservation/" + reservationId + "/") && files.contains(key);
    }

    @Override
    public String viewUrl(String key) {
        return "https://files.example/view/" + key;
    }

    @Override
    public void delete(String key) {
        files.remove(key);
    }

    /** What the provider's phone does after being given a slot: the file arrives at the key. */
    void uploaded(String key) {
        files.add(key);
    }

    boolean has(String key) {
        return files.contains(key);
    }
}
