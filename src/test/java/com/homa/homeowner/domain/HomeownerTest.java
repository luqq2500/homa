package com.homa.homeowner.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HomeownerTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");
    private static final HomeAddress SALAK_TINGGI =
            new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3");
    private static final TermsAgreement TERMS = new TermsAgreement("2026-12", AT);

    private static Homeowner aisyah() {
        return Homeowner.register(HomeownerId.generate(), "GOOGLE:1234", "Aisyah", SALAK_TINGGI, null, TERMS);
    }

    @Test
    @Tag("RES-1")
    void aisyahRegistersWithHerNameHerAddressItsCityAnArrivalNoteAndTheTerms() {
        Homeowner aisyah = aisyah();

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
        Homeowner withoutPhoto = aisyah();
        Homeowner withPhoto = Homeowner.register(
                HomeownerId.generate(), "GOOGLE:1234", "Aisyah", SALAK_TINGGI, new PhotoRef("photos/aisyah"), TERMS);

        assertThat(withoutPhoto.photo()).isEmpty();
        assertThat(withPhoto.photo()).contains(new PhotoRef("photos/aisyah"));
    }

    @Test
    @Tag("RES-1")
    void eachHomeownerGetsTheirOwnId() {
        assertThat(aisyah().id()).isNotEqualTo(aisyah().id());
    }

    @Test
    @Tag("RES-1")
    void aHomeownerNeedsEveryDetailTheRuleAsksFor() {
        HomeownerId id = HomeownerId.generate();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> Homeowner.register(id, "GOOGLE:1234", " ", SALAK_TINGGI, null, TERMS))
                .withMessage("The name is required");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Homeowner.register(id, null, "Aisyah", SALAK_TINGGI, null, TERMS))
                .withMessage("The Google or Apple account is required");
        assertThatNullPointerException()
                .isThrownBy(() -> Homeowner.register(id, "GOOGLE:1234", "Aisyah", null, null, TERMS))
                .withMessage("address");
        assertThatNullPointerException()
                .isThrownBy(() -> Homeowner.register(id, "GOOGLE:1234", "Aisyah", SALAK_TINGGI, null, null))
                .withMessage("terms");
        assertThatNullPointerException()
                .isThrownBy(() -> Homeowner.register(null, "GOOGLE:1234", "Aisyah", SALAK_TINGGI, null, TERMS))
                .withMessage("id");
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
    void aPhotoKeyAndAHomeownerIdCannotBeBlank() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PhotoRef(" ")).withMessage("The photo key is required");
        assertThatIllegalArgumentException().isThrownBy(() -> new HomeownerId("")).withMessage("The homeowner ID is required");
    }
}
