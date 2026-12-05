package com.homa.customer.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CustomerTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");
    private static final HomeAddress SALAK_TINGGI =
            new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3");
    private static final TermsAgreement TERMS = new TermsAgreement("2026-12", AT);

    private static Customer aisyah() {
        return Customer.register(CustomerId.generate(), "GOOGLE:1234", "Aisyah", SALAK_TINGGI, null, TERMS);
    }

    @Test
    @Tag("RES-1")
    void theCustomerRegistersWithHerNameHerAddressItsCityAnArrivalNoteAndTheTerms() {
        Customer aisyah = aisyah();

        assertThat(aisyah.name()).isEqualTo("Aisyah");
        assertThat(aisyah.address()).isEqualTo(SALAK_TINGGI);
        assertThat(aisyah.address().city()).isEqualTo("Salak Tinggi");
        assertThat(aisyah.address().arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
        assertThat(aisyah.terms()).isEqualTo(TERMS);
        assertThat(aisyah.account()).isEqualTo("GOOGLE:1234");
        assertThat(aisyah.id().value()).isNotBlank();
    }

    @Test
    @Tag("RES-1")
    void aProfilePhotoIsOptional() {
        Customer withoutPhoto = aisyah();
        Customer withPhoto = Customer.register(
                CustomerId.generate(), "GOOGLE:1234", "Aisyah", SALAK_TINGGI, new PhotoRef("photos/aisyah"), TERMS);

        assertThat(withoutPhoto.photo()).isEmpty();
        assertThat(withPhoto.photo()).contains(new PhotoRef("photos/aisyah"));
    }

    @Test
    @Tag("RES-1")
    void eachCustomerGetsTheirOwnId() {
        assertThat(aisyah().id()).isNotEqualTo(aisyah().id());
    }

    @Test
    @Tag("RES-1")
    void registrationNeedsNameAddressCityArrivalNoteAndTerms() {
        CustomerId id = CustomerId.generate();

        for (String missing : new String[] {null, "", " "}) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> Customer.register(id, "GOOGLE:1234", missing, SALAK_TINGGI, null, TERMS))
                    .withMessage("The name is required");
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> Customer.register(id, missing, "Aisyah", SALAK_TINGGI, null, TERMS))
                    .withMessage("The Google or Apple account is required");
        }
        assertThatNullPointerException()
                .isThrownBy(() -> Customer.register(id, "GOOGLE:1234", "Aisyah", null, null, TERMS))
                .withMessage("address");
        assertThatNullPointerException()
                .isThrownBy(() -> Customer.register(id, "GOOGLE:1234", "Aisyah", SALAK_TINGGI, null, null))
                .withMessage("terms");
        assertThatNullPointerException()
                .isThrownBy(() -> Customer.register(null, "GOOGLE:1234", "Aisyah", SALAK_TINGGI, null, TERMS))
                .withMessage("id");
    }

    @Test
    @Tag("RES-1")
    void aHomeAddressKeepsTheAddressTheCityAndTheArrivalNoteItWasGiven() {
        assertThat(SALAK_TINGGI.address()).isEqualTo("12 Jalan Salak 3");
        assertThat(SALAK_TINGGI.city()).isEqualTo("Salak Tinggi");
        assertThat(SALAK_TINGGI.arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
    }

    @Test
    @Tag("RES-1")
    void aHomeAddressNeedsTheAddressItsCityAndAnArrivalNote() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new HomeAddress("", "Salak Tinggi", "Guardhouse"))
                .withMessage("The home address is required");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new HomeAddress("12 Jalan Salak 3", null, "Guardhouse"))
                .withMessage("The city is required");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", " "))
                .withMessage("The arrival note is required");
    }

    @Test
    @Tag("RES-1")
    void agreeingToTheTermsNeedsAVersionAndATime() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TermsAgreement(" ", AT))
                .withMessage("The Terms of Service version is required");
        assertThatNullPointerException().isThrownBy(() -> new TermsAgreement("2026-12", null)).withMessage("agreedAt");
    }

    @Test
    void aPhotoKeyAndACustomerIdCannotBeBlank() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PhotoRef(" ")).withMessage("The photo key is required");
        assertThatIllegalArgumentException().isThrownBy(() -> new CustomerId("")).withMessage("The customer ID is required");
    }
}
