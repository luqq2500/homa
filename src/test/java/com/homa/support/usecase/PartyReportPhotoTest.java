package com.homa.support.usecase;

import static com.homa.support.usecase.SupportWorld.CUSTOMER;
import static com.homa.support.usecase.SupportWorld.PROVIDER;
import static com.homa.support.usecase.SupportWorld.RESERVATION;
import static com.homa.support.usecase.SupportWorld.SATURDAY_10_10;
import static com.homa.support.usecase.SupportWorld.STRANGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.support.usecase.dto.AnswerReportRequest;
import com.homa.support.usecase.dto.FileReportRequest;
import com.homa.support.usecase.dto.FileReportResponse;
import com.homa.support.usecase.dto.RequestReportPhotoUploadRequest;
import com.homa.support.usecase.dto.RequestReportPhotoUploadResponse;
import com.homa.support.usecase.exception.PhotoNotUploaded;
import com.homa.support.usecase.exception.ReservationNotFound;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** A photo goes straight to storage, so a party first asks where to put it, and only a photo that arrived can be quoted. */
class PartyReportPhotoTest {

    private static final String PHOTO_NEEDED = "Upload the photo for this reservation before sending it with the report";

    private final SupportWorld world = new SupportWorld();

    @BeforeEach
    void theJobHasStarted() {
        world.theSaturdayJobIsRequested();
        world.clockMovesTo(SATURDAY_10_10);
    }

    private RequestReportPhotoUploadRequest request(String account, String reservationId, String type) {
        return new RequestReportPhotoUploadRequest(account, reservationId, type, 200_000);
    }

    @Test
    @Tag("REPORT-3")
    void theCustomerAndTheProviderOfTheReservationAreGivenAPlaceToUploadAPhoto() {
        RequestReportPhotoUploadResponse forCustomer =
                world.photoUpload.requestUpload(request(CUSTOMER, RESERVATION, "image/jpeg"));
        RequestReportPhotoUploadResponse forProvider =
                world.photoUpload.requestUpload(request(PROVIDER, RESERVATION, "image/png"));

        assertThat(forCustomer.key()).startsWith("report/" + RESERVATION + "/");
        assertThat(forCustomer.uploadUrl()).endsWith(forCustomer.key());
        assertThat(forCustomer.contentType()).isEqualTo("image/jpeg");
        assertThat(forCustomer.expiresAt()).isEqualTo(InMemoryMediaStore.SLOT_EXPIRES);
        assertThat(forProvider.contentType()).isEqualTo("image/png");
        assertThat(forProvider.key()).isNotEqualTo(forCustomer.key());
    }

    @Test
    @Tag("REPORT-3")
    void aStrangerOrAnUnknownReservationIsGivenNoPlaceToUpload() {
        assertThatThrownBy(() -> world.photoUpload.requestUpload(request(STRANGER, RESERVATION, "image/jpeg")))
                .isInstanceOf(ReservationNotFound.class)
                .hasMessage("There is no reservation reservation-1 for you");
        assertThatThrownBy(() -> world.photoUpload.requestUpload(request(CUSTOMER, "no-such-reservation", "image/jpeg")))
                .isInstanceOf(ReservationNotFound.class);
    }

    @Test
    @Tag("REPORT-3")
    void aFileThatIsNotAPhotoIsRefused() {
        assertThatThrownBy(() -> world.photoUpload.requestUpload(request(CUSTOMER, RESERVATION, "application/pdf")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A photo is a JPEG, PNG, WebP or HEIC image");
    }

    @Test
    @Tag("REPORT-3")
    void aReportCannotQuoteAPhotoThatWasNeverUploaded() {
        String slotOnly = world.photoUpload
                .requestUpload(request(CUSTOMER, RESERVATION, "image/jpeg"))
                .key();

        assertThatThrownBy(() -> world.fileReport.file(
                        new FileReportRequest(CUSTOMER, RESERVATION, "OTHER", "Vase cracked", slotOnly, null, null)))
                .isInstanceOf(PhotoNotUploaded.class)
                .hasMessage(PHOTO_NEEDED);
        assertThatThrownBy(() -> world.fileReport.file(new FileReportRequest(
                        CUSTOMER, RESERVATION, "OTHER", "Vase cracked", "report/" + RESERVATION + "/made-up", null, null)))
                .isInstanceOf(PhotoNotUploaded.class);
        assertThat(world.reports.count()).isZero();
        assertThat(world.publisher.published()).isEmpty();
    }

    @Test
    @Tag("REPORT-3")
    void aReportCannotQuoteAPhotoUploadedForAnotherReservation() {
        world.media.uploaded("report/reservation-2/photo-9");

        assertThatThrownBy(() -> world.fileReport.file(new FileReportRequest(
                        CUSTOMER, RESERVATION, "OTHER", "Vase cracked", "report/reservation-2/photo-9", null, null)))
                .isInstanceOf(PhotoNotUploaded.class);
        assertThat(world.reports.count()).isZero();
    }

    @Test
    @Tag("REPORT-5")
    void anAnswerCannotQuoteAPhotoThatWasNeverUploaded() {
        FileReportResponse filed = world.theCustomerReportsTheProviderDidNotCome();

        assertThatThrownBy(() -> world.answerReport.answer(new AnswerReportRequest(
                        PROVIDER, filed.reportId(), "We were at the door", "report/" + RESERVATION + "/made-up", null, null)))
                .isInstanceOf(PhotoNotUploaded.class)
                .hasMessage(PHOTO_NEEDED);
        assertThatThrownBy(() -> world.answerReport.answer(new AnswerReportRequest(
                        PROVIDER, filed.reportId(), "We were at the door", "report/reservation-2/photo-9", null, null)))
                .isInstanceOf(PhotoNotUploaded.class);
        assertThat(world.reports.find(new com.homa.support.domain.ReportId(filed.reportId())).orElseThrow().answers())
                .isEmpty();
    }

    @Test
    @Tag("REPORT-5")
    void anAnswerWithoutAPhotoNeedsNoUpload() {
        FileReportResponse filed = world.theCustomerReportsTheProviderDidNotCome();

        var answered = world.answerReport.answer(
                new AnswerReportRequest(PROVIDER, filed.reportId(), "We were at the door", null, null, null));

        assertThat(answered.answers()).isEqualTo(1);
    }
}
