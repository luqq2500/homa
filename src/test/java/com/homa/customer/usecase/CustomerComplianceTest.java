package com.homa.customer.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.customer.domain.PrivacyNotice;
import com.homa.customer.usecase.dto.DeleteCustomerAccountRequest;
import com.homa.customer.usecase.dto.ExportPersonalDataRequest;
import com.homa.customer.usecase.dto.ExportPersonalDataResponse;
import com.homa.customer.usecase.dto.ReadPrivacyNoticeResponse;
import com.homa.customer.usecase.dto.RegisterCustomerRequest;
import com.homa.customer.usecase.dto.RequestProfilePhotoUploadRequest;
import com.homa.customer.usecase.exception.CustomerNotFound;
import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.testsupport.SettableClock;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What Support does with a customer's data: read the privacy notice, answer a data request and delete an account. */
class CustomerComplianceTest {

    private static final String TERMS = "2026-12";

    private final InMemoryCustomers customers = new InMemoryCustomers();
    private final RecordingCustomerIEPublisher publisher = new RecordingCustomerIEPublisher();
    private final SettableClock clock = SettableClock.atStart();
    private final InMemoryMediaStore media = new InMemoryMediaStore();
    private final CustomerRegister register = new CustomerRegister(customers, publisher, media, clock, TERMS);
    private final SupportDeleteCustomerAccount delete =
            new SupportDeleteCustomerAccount(customers, publisher, media, clock);
    private final SupportExportCustomerData export = new SupportExportCustomerData(customers, media);
    private final CustomerRequestProfilePhotoUpload upload = new CustomerRequestProfilePhotoUpload(media);
    private String photo;

    private String aCustomerRegisters(String account) {
        photo = upload.requestUpload(new RequestProfilePhotoUploadRequest(account, "image/jpeg", 200_000)).key();
        media.uploaded(photo);
        return register.register(new RegisterCustomerRequest(
                        account, "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse", photo, TERMS))
                .customerId();
    }

    @Test
    void anyoneReadsThePrivacyNoticeInBothLanguagesWithItsVersion() {
        VisitorReadPrivacyNotice read = new VisitorReadPrivacyNotice(
                () -> new PrivacyNotice(TERMS, "Notis Privasi", "Privacy Notice"));

        ReadPrivacyNoticeResponse notice = read.read();

        assertThat(notice).isEqualTo(new ReadPrivacyNoticeResponse(TERMS, "Notis Privasi", "Privacy Notice"));
    }

    @Test
    void deletingACustomerForgetsThemAndTellsEveryContext() {
        String id = aCustomerRegisters("GOOGLE:1234");
        publisher.clear();

        delete.delete(new DeleteCustomerAccountRequest(id));

        assertThat(customers.findByAccount("GOOGLE:1234")).isEmpty();
        assertThat(media.has(photo)).isFalse();
        assertThat(publisher.published(CustomerDataErasedIE.class)).singleElement().satisfies(event -> {
            assertThat(event.customerId()).isEqualTo(id);
            assertThat(event.occurredAt()).isEqualTo(clock.instant());
            assertThat(event.eventId()).isNotBlank();
        });
    }

    @Test
    void aDeletedAccountCanRegisterAgainAsANewCustomer() {
        String id = aCustomerRegisters("GOOGLE:1234");
        delete.delete(new DeleteCustomerAccountRequest(id));

        String again = aCustomerRegisters("GOOGLE:1234");

        assertThat(again).isNotEqualTo(id);
    }

    @Test
    void aCustomerWhoDoesNotExistCannotBeDeletedAndNothingIsTold() {
        media.uploaded("customer/GOOGLE:1234/photo-9");

        assertThatThrownBy(() -> delete.delete(new DeleteCustomerAccountRequest("nobody")))
                .isInstanceOf(CustomerNotFound.class)
                .hasMessage("There is no customer nobody");
        assertThat(media.has("customer/GOOGLE:1234/photo-9")).isTrue();
        assertThat(publisher.published(CustomerDataErasedIE.class)).isEmpty();
    }

    @Test
    void theExportHoldsTheCustomersProfileAndWhatTheyAgreedTo() {
        String id = aCustomerRegisters("GOOGLE:1234");

        ExportPersonalDataResponse exported = export.export(new ExportPersonalDataRequest(id));

        assertThat(exported.customerId()).isEqualTo(id);
        assertThat(exported.account()).isEqualTo("GOOGLE:1234");
        assertThat(exported.data()).containsOnlyKeys("profile");
        assertThat((Map<String, Object>) exported.data().get("profile"))
                .containsEntry("name", "Aisyah")
                .containsEntry("account", "GOOGLE:1234")
                .containsEntry("address", "12 Jalan Salak 3")
                .containsEntry("city", "Salak Tinggi")
                .containsEntry("arrivalNote", "Guardhouse")
                .containsEntry("photo", "https://files.example/view/" + photo)
                .containsEntry("termsVersion", TERMS)
                .containsEntry("termsAgreedAt", clock.instant().toString());
    }

    @Test
    void theExportOfACustomerWhoDoesNotExistIsRefused() {
        assertThatThrownBy(() -> export.export(new ExportPersonalDataRequest("nobody")))
                .isInstanceOf(CustomerNotFound.class);
    }
}
