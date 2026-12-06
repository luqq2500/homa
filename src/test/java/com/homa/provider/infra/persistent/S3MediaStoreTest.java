package com.homa.provider.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.testsupport.TestMedia;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;

/** Face photos against a real S3 stand-in: each file belongs to one person and is found only by its key. */
class S3MediaStoreTest {

    private final MediaStore store = new S3MediaStore(TestMedia.files());

    private static void put(MediaStore.Slot slot, byte[] file) throws Exception {
        HttpResponse<Void> stored = HttpClient.newHttpClient()
                .send(
                        HttpRequest.newBuilder(URI.create(slot.url()))
                                .header("Content-Type", slot.contentType())
                                .PUT(HttpRequest.BodyPublishers.ofByteArray(file))
                                .build(),
                        HttpResponse.BodyHandlers.discarding());
        assertThat(stored.statusCode()).isEqualTo(200);
    }

    @Test
    void aPhotoIsKeptUnderItsPersonAndFoundOnlyOnceItIsUploaded() throws Exception {
        MediaStore.Slot slot = store.slot("person-1", "image/jpeg", 3);

        assertThat(slot.key()).startsWith("person/person-1/");
        assertThat(store.holds("person-1", slot.key())).isFalse();

        put(slot, new byte[] {1, 2, 3});

        assertThat(store.holds("person-1", slot.key())).isTrue();
    }

    @Test
    void aPhotoOfOnePersonIsNotFoundForAnother() throws Exception {
        MediaStore.Slot slot = store.slot("person-2", "image/png", 3);
        put(slot, new byte[] {1, 2, 3});

        assertThat(store.holds("person-3", slot.key())).isFalse();
        assertThat(store.holds("person-2", null)).isFalse();
    }

    @Test
    void aDeletedPhotoIsGoneAndDeletingItAgainIsNotAnError() throws Exception {
        MediaStore.Slot slot = store.slot("person-4", "image/webp", 3);
        put(slot, new byte[] {7, 8, 9});

        store.delete(slot.key());
        store.delete(slot.key());

        assertThat(store.holds("person-4", slot.key())).isFalse();
    }
}
