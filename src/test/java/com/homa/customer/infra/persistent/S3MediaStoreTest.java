package com.homa.customer.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.customer.usecase.port.out.MediaStore;
import com.homa.testsupport.TestMedia;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;

/** Profile photos against a real S3 stand-in: each file belongs to one account and is found only by its key. */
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
    void aPhotoIsFoundOnlyOnceItIsUploadedAndItsKeyDoesNotSayWhoseItIs() throws Exception {
        MediaStore.Slot slot = store.slot("GOOGLE:google-aisyah", "image/jpeg", 3);

        assertThat(slot.key()).startsWith("customer/").doesNotContain("aisyah").doesNotContain("GOOGLE");
        assertThat(store.holds("GOOGLE:google-aisyah", slot.key())).isFalse();

        put(slot, new byte[] {1, 2, 3});

        assertThat(store.holds("GOOGLE:google-aisyah", slot.key())).isTrue();
    }

    @Test
    void aPhotoOfOneAccountIsNotFoundForAnother() throws Exception {
        MediaStore.Slot slot = store.slot("GOOGLE:google-mei", "image/png", 3);
        put(slot, new byte[] {1, 2, 3});

        assertThat(store.holds("GOOGLE:google-farid", slot.key())).isFalse();
        assertThat(store.holds("GOOGLE:google-mei", null)).isFalse();
    }

    @Test
    void aLinkToReadThePhotoWorksUntilThePhotoIsDeleted() throws Exception {
        MediaStore.Slot slot = store.slot("GOOGLE:google-zainab", "image/webp", 3);
        put(slot, new byte[] {7, 8, 9});
        HttpClient http = HttpClient.newHttpClient();
        HttpRequest read = HttpRequest.newBuilder(URI.create(store.viewUrl(slot.key()))).GET().build();

        HttpResponse<byte[]> seen = http.send(read, HttpResponse.BodyHandlers.ofByteArray());
        store.delete(slot.key());
        store.delete(slot.key());

        assertThat(seen.statusCode()).isEqualTo(200);
        assertThat(seen.body()).containsExactly(7, 8, 9);
        assertThat(store.holds("GOOGLE:google-zainab", slot.key())).isFalse();
    }
}
