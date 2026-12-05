package com.homa.homeowner.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.homeowner.usecase.dto.RegisterHomeownerRequest;
import com.homa.homeowner.usecase.dto.RegisterHomeownerResponse;
import com.homa.homeowner.usecase.exception.HomeownerAlreadyRegistered;
import com.homa.homeowner.usecase.exception.TermsNotAgreed;
import com.homa.ie.events.HomeownerProfileChangedIE;
import com.homa.testsupport.SettableClock;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RegisterHomeownerTest {

    private static final String TERMS = "2026-12";

    private final InMemoryHomeowners homeowners = new InMemoryHomeowners();
    private final RecordingHomeownerIEPublisher publisher = new RecordingHomeownerIEPublisher();
    private final SettableClock clock = SettableClock.atStart();
    private final HomeownerRegister register = new HomeownerRegister(homeowners, publisher, clock, TERMS);

    private static RegisterHomeownerRequest aisyah(String account) {
        return new RegisterHomeownerRequest(
                account, "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3", null, TERMS);
    }

    @Test
    @Tag("RES-1")
    void aisyahRegistersWithHerAddressAndAnArrivalNoteAndAgreesToTheTerms() {
        RegisterHomeownerResponse response = register.register(aisyah("GOOGLE:1234"));

        var saved = homeowners.findByAccount("GOOGLE:1234").orElseThrow();
        assertThat(saved.id().value()).isEqualTo(response.homeownerId());
        assertThat(saved.name()).isEqualTo("Aisyah");
        assertThat(saved.address().city()).isEqualTo("Salak Tinggi");
        assertThat(saved.terms().version()).isEqualTo(TERMS);
        assertThat(saved.terms().agreedAt()).isEqualTo(clock.instant());
    }

    @Test
    @Tag("RES-1")
    void aProfilePhotoCanBeGivenButNeedNotBe() {
        register.register(new RegisterHomeownerRequest(
                "GOOGLE:1", "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse", "photos/aisyah", TERMS));
        register.register(aisyah("GOOGLE:2"));

        assertThat(homeowners.findByAccount("GOOGLE:1").orElseThrow().photo()).isPresent();
        assertThat(homeowners.findByAccount("GOOGLE:2").orElseThrow().photo()).isEmpty();
    }

    @Test
    @Tag("RES-1")
    void otherContextsAreToldAboutTheProfileAReservationIsMadeWith() {
        RegisterHomeownerResponse response = register.register(aisyah("GOOGLE:1234"));

        assertThat(publisher.published()).hasSize(1);
        HomeownerProfileChangedIE event = (HomeownerProfileChangedIE) publisher.published().get(0);
        assertThat(event.homeownerId()).isEqualTo(response.homeownerId());
        assertThat(event.account()).isEqualTo("GOOGLE:1234");
        assertThat(event.address()).isEqualTo("12 Jalan Salak 3");
        assertThat(event.city()).isEqualTo("Salak Tinggi");
        assertThat(event.arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
        assertThat(event.occurredAt()).isEqualTo(clock.instant());
        assertThat(event.eventId()).isNotBlank();
    }

    @Test
    @Tag("RES-1")
    void aHomeownerWhoDoesNotAgreeToTheCurrentTermsIsNotRegistered() {
        RegisterHomeownerRequest oldTerms = new RegisterHomeownerRequest(
                "GOOGLE:1234", "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse", null, "2025-01");
        RegisterHomeownerRequest noTerms = new RegisterHomeownerRequest(
                "GOOGLE:1234", "Aisyah", "12 Jalan Salak 3", "Salak Tinggi", "Guardhouse", null, null);

        assertThatThrownBy(() -> register.register(oldTerms))
                .isInstanceOf(TermsNotAgreed.class)
                .hasMessage("Agree to the Terms of Service, version 2026-12");
        assertThatThrownBy(() -> register.register(noTerms)).isInstanceOf(TermsNotAgreed.class);
        assertThat(homeowners.count()).isZero();
        assertThat(publisher.published()).isEmpty();
    }

    @Test
    @Tag("RES-1")
    void aRegistrationMissingADetailIsRefusedAndNothingIsKept() {
        RegisterHomeownerRequest noCity = new RegisterHomeownerRequest(
                "GOOGLE:1234", "Aisyah", "12 Jalan Salak 3", " ", "Guardhouse", null, TERMS);

        assertThatIllegalArgumentException().isThrownBy(() -> register.register(noCity)).withMessage("The city is required");
        assertThat(homeowners.count()).isZero();
        assertThat(publisher.published()).isEmpty();
    }

    @Test
    @Tag("RES-2")
    void oneGoogleOrAppleAccountHoldsOneHomeownerAccount() {
        register.register(aisyah("GOOGLE:1234"));

        assertThatThrownBy(() -> register.register(aisyah("GOOGLE:1234")))
                .isInstanceOf(HomeownerAlreadyRegistered.class)
                .hasMessage("This Google or Apple account already has a homeowner account");

        assertThat(homeowners.count()).isEqualTo(1);
        assertThat(publisher.published()).hasSize(1);
    }

    @Test
    @Tag("RES-2")
    void theSameNumberAtGoogleAndAtAppleAreTwoAccountsAndSoTwoHomeowners() {
        register.register(aisyah("GOOGLE:1234"));
        register.register(aisyah("APPLE:1234"));

        assertThat(homeowners.count()).isEqualTo(2);
    }
}
