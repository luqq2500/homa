package com.homa.customer.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.customer.usecase.dto.RegisterCustomerRequest;
import com.homa.customer.usecase.dto.RegisterCustomerResponse;
import com.homa.customer.usecase.dto.RequestProfilePhotoUploadRequest;
import com.homa.customer.usecase.dto.RequestProfilePhotoUploadResponse;
import com.homa.customer.usecase.exception.CustomerAlreadyRegistered;
import com.homa.customer.usecase.exception.PhotoNotUploaded;
import com.homa.customer.usecase.exception.TermsNotAgreed;
import com.homa.ie.events.CustomerProfileChangedIE;
import com.homa.testsupport.SettableClock;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RegisterCustomerTest {

    private static final String TERMS = "2026-12";

    private final InMemoryCustomers customers = new InMemoryCustomers();
    private final RecordingCustomerIEPublisher publisher = new RecordingCustomerIEPublisher();
    private final InMemoryMediaStore media = new InMemoryMediaStore();
    private final SettableClock clock = SettableClock.atStart();
    private final CustomerRegister register = new CustomerRegister(customers, publisher, media, clock, TERMS);
    private final CustomerRequestProfilePhotoUpload upload = new CustomerRequestProfilePhotoUpload(media);

    private static RegisterCustomerRequest aisyah(String account) {
        return new RegisterCustomerRequest(
                account, "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3", null, TERMS);
    }

    private String anUploadedPhoto(String account) {
        String key = upload.requestUpload(new RequestProfilePhotoUploadRequest(account, "image/jpeg", 200_000)).key();
        media.uploaded(key);
        return key;
    }

    @Test
    @Tag("RES-1")
    void aSignedInPersonIsGivenAPlaceToUploadAProfilePhotoBeforeRegistering() {
        RequestProfilePhotoUploadResponse slot =
                upload.requestUpload(new RequestProfilePhotoUploadRequest("GOOGLE:1", "image/png", 200_000));

        assertThat(slot.key()).startsWith("customer/GOOGLE:1/");
        assertThat(slot.uploadUrl()).endsWith(slot.key());
        assertThat(slot.contentType()).isEqualTo("image/png");
        assertThat(slot.expiresAt()).isEqualTo(InMemoryMediaStore.SLOT_EXPIRES);
    }

    @Test
    @Tag("RES-1")
    void aFileThatIsNotAPhotoIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> upload.requestUpload(
                        new RequestProfilePhotoUploadRequest("GOOGLE:1", "application/pdf", 200_000)))
                .withMessage("A photo is a JPEG, PNG, WebP or HEIC image");
    }

    @Test
    @Tag("RES-1")
    void aPhotoThatWasNeverUploadedCannotBeUsedToRegister() {
        String slotOnly = upload.requestUpload(new RequestProfilePhotoUploadRequest("GOOGLE:1", "image/jpeg", 200_000))
                .key();

        assertThatThrownBy(() -> register.register(new RegisterCustomerRequest(
                        "GOOGLE:1", "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse", slotOnly, TERMS)))
                .isInstanceOf(PhotoNotUploaded.class)
                .hasMessage("Upload the profile photo before you register with it");
        assertThat(customers.findByAccount("GOOGLE:1")).isEmpty();
        assertThat(publisher.published()).isEmpty();
    }

    @Test
    @Tag("RES-1")
    void aPhotoUploadedForAnotherAccountCannotBeUsedToRegister() {
        String someoneElses = anUploadedPhoto("GOOGLE:2");

        assertThatThrownBy(() -> register.register(new RegisterCustomerRequest(
                        "GOOGLE:1", "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse", someoneElses, TERMS)))
                .isInstanceOf(PhotoNotUploaded.class);
        assertThat(customers.findByAccount("GOOGLE:1")).isEmpty();
    }

    @Test
    @Tag("RES-1")
    void theCustomerRegistersWithHerAddressAndAnArrivalNoteAndAgreesToTheTerms() {
        RegisterCustomerResponse response = register.register(aisyah("GOOGLE:1234"));

        var saved = customers.findByAccount("GOOGLE:1234").orElseThrow();
        assertThat(saved.id().value()).isEqualTo(response.customerId());
        assertThat(saved.name()).isEqualTo("Aisyah");
        assertThat(saved.address().city()).isEqualTo("Salak Tinggi");
        assertThat(saved.terms().version()).isEqualTo(TERMS);
        assertThat(saved.terms().agreedAt()).isEqualTo(clock.instant());
    }

    @Test
    @Tag("RES-1")
    void aProfilePhotoCanBeGivenButNeedNotBe() {
        String photo = anUploadedPhoto("GOOGLE:1");
        register.register(new RegisterCustomerRequest(
                "GOOGLE:1", "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse", photo, TERMS));
        register.register(aisyah("GOOGLE:2"));

        assertThat(customers.findByAccount("GOOGLE:1").orElseThrow().photo().orElseThrow().key()).isEqualTo(photo);
        assertThat(customers.findByAccount("GOOGLE:2").orElseThrow().photo()).isEmpty();
    }

    @Test
    @Tag("RES-1")
    void otherContextsAreToldAboutTheProfileAReservationIsMadeWith() {
        RegisterCustomerResponse response = register.register(aisyah("GOOGLE:1234"));

        assertThat(publisher.published()).hasSize(1);
        CustomerProfileChangedIE event = (CustomerProfileChangedIE) publisher.published().get(0);
        assertThat(event.customerId()).isEqualTo(response.customerId());
        assertThat(event.account()).isEqualTo("GOOGLE:1234");
        assertThat(event.address()).isEqualTo("12 Jalan Salak 3");
        assertThat(event.city()).isEqualTo("Salak Tinggi");
        assertThat(event.arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
        assertThat(event.occurredAt()).isEqualTo(clock.instant());
        assertThat(event.eventId()).isNotBlank();
    }

    @Test
    @Tag("RES-1")
    void aCustomerWhoDoesNotAgreeToTheCurrentTermsIsNotRegistered() {
        RegisterCustomerRequest oldTerms = new RegisterCustomerRequest(
                "GOOGLE:1234", "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse", null, "2025-01");
        RegisterCustomerRequest noTerms = new RegisterCustomerRequest(
                "GOOGLE:1234", "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse", null, null);

        assertThatThrownBy(() -> register.register(oldTerms))
                .isInstanceOf(TermsNotAgreed.class)
                .hasMessage("Agree to the Terms of Service, version 2026-12");
        assertThatThrownBy(() -> register.register(noTerms)).isInstanceOf(TermsNotAgreed.class);
        assertThat(customers.count()).isZero();
        assertThat(publisher.published()).isEmpty();
    }

    @Test
    @Tag("RES-1")
    void aRegistrationMissingADetailIsRefusedAndNothingIsKept() {
        RegisterCustomerRequest noCity = new RegisterCustomerRequest(
                "GOOGLE:1234", "Aisyah", "12 Jalan Salak 3", " ", "Guardhouse", null, TERMS);

        assertThatIllegalArgumentException().isThrownBy(() -> register.register(noCity)).withMessage("The city is required");
        assertThat(customers.count()).isZero();
        assertThat(publisher.published()).isEmpty();
    }

    @Test
    @Tag("RES-2")
    void oneSignInHoldsOneCustomer() {
        register.register(aisyah("GOOGLE:1234"));

        assertThatThrownBy(() -> register.register(aisyah("GOOGLE:1234")))
                .isInstanceOf(CustomerAlreadyRegistered.class)
                .hasMessage("This Google or Apple account already has a customer account");

        assertThat(customers.count()).isEqualTo(1);
        assertThat(publisher.published()).hasSize(1);
    }

    @Test
    @Tag("RES-2")
    void theSameNumberAtGoogleAndAtAppleAreTwoAccountsAndSoTwoCustomers() {
        register.register(aisyah("GOOGLE:1234"));
        register.register(aisyah("APPLE:1234"));

        assertThat(customers.count()).isEqualTo(2);
    }
}
