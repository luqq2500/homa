package com.homa.support.usecase.port.out;

import java.time.Instant;

/** Where Support keeps the photos of reports and their answers. A file is kept for one reservation and found only by its key. */
public interface MediaStore {

    /** Where to upload one file for a reservation, what to send with it, and the key to quote afterwards. */
    record Slot(String key, String url, String contentType, Instant expiresAt) {}

    /** A place to upload one photo of this type and size for the reservation. Refuses anything that is not a photo. */
    Slot slot(String reservationId, String contentType, long sizeBytes);

    /** True when this key is a file that was uploaded for this reservation. */
    boolean holds(String reservationId, String key);

    /** A link to read the file, which works for a short time. */
    String viewUrl(String key);

    /** Removes the file. A file that is already gone is not an error. */
    void delete(String key);
}
