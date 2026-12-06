package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.reservation.usecase.dto.RequestAfterPhotoUploadRequest;
import com.homa.reservation.usecase.dto.RequestAfterPhotoUploadResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The photo goes straight to storage, so the provider first asks where to put it. */
class ProviderRequestAfterPhotoUploadTest {

    private final ReservationWorld world = new ReservationWorld();

    private RequestAfterPhotoUploadRequest request(String account, String reservationId, String type) {
        return new RequestAfterPhotoUploadRequest(account, reservationId, type, 200_000);
    }

    @Test
    @Tag("HANDLE-3")
    void theProviderOfTheJobIsGivenAPlaceToUploadAnAfterPhoto() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        RequestAfterPhotoUploadResponse slot =
                world.photoUpload.requestUpload(request(ReservationWorld.AZMAN, reservationId, "image/jpeg"));

        assertThat(slot.key()).startsWith("reservation/" + reservationId + "/");
        assertThat(slot.uploadUrl()).endsWith(slot.key());
        assertThat(slot.contentType()).isEqualTo("image/jpeg");
        assertThat(slot.expiresAt()).isEqualTo(InMemoryMediaStore.SLOT_EXPIRES);
    }

    @Test
    @Tag("HANDLE-3")
    void eachRequestGivesANewKey() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        String first = world.photoUpload.requestUpload(request(ReservationWorld.AZMAN, reservationId, "image/png")).key();
        String second = world.photoUpload.requestUpload(request(ReservationWorld.AZMAN, reservationId, "image/png")).key();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @Tag("HANDLE-3")
    void onlyTheProviderOfTheJobIsGivenAPlaceToUpload() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        assertThatThrownBy(() -> world.photoUpload.requestUpload(
                        request(ReservationWorld.AISYAH, reservationId, "image/jpeg")))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> world.photoUpload.requestUpload(
                        request("GOOGLE:google-rina", reservationId, "image/jpeg")))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> world.photoUpload.requestUpload(
                        request(ReservationWorld.AZMAN, "no-such-reservation", "image/jpeg")))
                .isInstanceOf(ReservationNotFound.class);
    }

    @Test
    @Tag("HANDLE-3")
    void aFileThatIsNotAPhotoIsRefused() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        assertThatThrownBy(() -> world.photoUpload.requestUpload(
                        request(ReservationWorld.AZMAN, reservationId, "application/pdf")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A photo is a JPEG, PNG, WebP or HEIC image");
    }
}
