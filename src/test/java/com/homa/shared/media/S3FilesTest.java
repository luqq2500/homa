package com.homa.shared.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.testsupport.TestMedia;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Photos in a real S3 stand-in: uploaded through a signed link, found, read back through another, and deleted. */
class S3FilesTest {

    private final S3Files files = TestMedia.files();
    private final HttpClient http = HttpClient.newHttpClient();

    private int put(S3Files.Slot slot, byte[] bytes) throws Exception {
        HttpRequest upload = HttpRequest.newBuilder(URI.create(slot.url()))
                .header("Content-Type", slot.contentType())
                .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes))
                .build();
        return http.send(upload, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @Test
    void aPhotoUploadedThroughItsSlotIsFoundReadBackAndThenDeleted() throws Exception {
        byte[] photo = "not really a jpeg".getBytes(StandardCharsets.UTF_8);
        S3Files.Slot slot = files.slot("reservation/r-1", "image/jpeg", photo.length);

        assertThat(put(slot, photo)).isEqualTo(200);

        assertThat(files.exists(slot.key())).isTrue();
        HttpResponse<byte[]> read = http.send(
                HttpRequest.newBuilder(URI.create(files.viewUrl(slot.key()))).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(read.statusCode()).isEqualTo(200);
        assertThat(read.body()).isEqualTo(photo);

        files.delete(slot.key());

        assertThat(files.exists(slot.key())).isFalse();
    }

    @Test
    void aFileThatWasNeverUploadedIsNotThereAndDeletingItIsHarmless() {
        S3Files.Slot slot = files.slot("reservation/r-2", "image/png", 10);

        assertThat(files.exists(slot.key())).isFalse();
        files.delete(slot.key());
        assertThat(files.exists(slot.key())).isFalse();
    }

    @Test
    void everySlotHasItsOwnKeyUnderTheGivenPrefix() {
        S3Files.Slot first = files.slot("chat/c-1", "image/webp", 10);
        S3Files.Slot second = files.slot("chat/c-1", "image/webp", 10);

        assertThat(first.key()).startsWith("chat/c-1/");
        assertThat(second.key()).startsWith("chat/c-1/");
        assertThat(first.key()).isNotEqualTo(second.key());
    }

    @Test
    void aSlotAllowsOnlyTheStatedTypeAndSizeForTenMinutes() {
        Instant before = Instant.now();

        S3Files.Slot slot = files.slot("customer/g-1", "image/heic", 2048);

        String signed = URLDecoder.decode(slot.url(), StandardCharsets.UTF_8);
        assertThat(signed).contains("content-type").contains("content-length");
        assertThat(slot.contentType()).isEqualTo("image/heic");
        assertThat(slot.expiresAt()).isBetween(before.plusSeconds(9 * 60), Instant.now().plusSeconds(10 * 60 + 5));
    }

    @Test
    void onlyImagesOfAReasonableSizeAreAccepted() {
        assertThatThrownBy(() -> files.slot("p", "application/pdf", 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A photo is a JPEG, PNG, WebP or HEIC image");
        assertThatThrownBy(() -> files.slot("p", "image/jpeg", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A photo is at most 10 MB");
        assertThatThrownBy(() -> files.slot("p", "image/jpeg", 10L * 1024 * 1024 + 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A photo is at most 10 MB");
        assertThat(files.slot("p", "image/jpeg", 10L * 1024 * 1024)).isNotNull();
    }
}
