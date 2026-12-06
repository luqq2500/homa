package com.homa.provider.usecase.port.out;

import java.time.Instant;

/** Where Provider keeps the face photos of the people on a team. A file is kept for one person and found only by its key. */
public interface MediaStore {

    /** Where to upload one file for a person, what to send with it, and the key to quote afterwards. */
    record Slot(String key, String url, String contentType, Instant expiresAt) {}

    /** A place to upload one photo of this type and size for the person. Refuses anything that is not a photo. */
    Slot slot(String personId, String contentType, long sizeBytes);

    /** True when this key is a file that was uploaded for this person. */
    boolean holds(String personId, String key);

    /** Removes the file. A file that is already gone is not an error. */
    void delete(String key);
}
