package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.AZMAN;
import static com.homa.provider.usecase.ProviderWorld.GOOGLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.IdentityCheck;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.PhotoRef;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.Residency;
import com.homa.provider.domain.SignInProvider;
import com.homa.provider.domain.SignInSubject;
import com.homa.provider.domain.exception.ProviderRuleViolation;
import com.homa.provider.usecase.dto.OnboardProviderRequest;
import com.homa.provider.usecase.dto.OnboardProviderResponse;
import com.homa.provider.usecase.exception.ProviderAlreadyOpened;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class OnboardProviderTest {

    private final ProviderWorld world = new ProviderWorld();

    @Test
    @Tag("SETUP-1")
    void azmanVerifiesWithHisMyKadAndOpensKemasHome() {
        OnboardProviderResponse opened = world.azmanOpensKemasHome();

        Provider kemasHome = world.providers.findById(new ProviderId(opened.providerId())).orElseThrow();
        assertThat(kemasHome.name()).isEqualTo("Kemas Home");
        assertThat(kemasHome.personId()).isEqualTo(new PersonId(opened.personId()));
        assertThat(kemasHome.signInSubject()).isEqualTo(new SignInSubject(SignInProvider.GOOGLE, AZMAN));
        assertThat(kemasHome.reservable()).isFalse();
    }

    @Test
    @Tag("SETUP-5")
    void homaHoldsTheProvidersNamePhotoVerificationResultAndNumber() {
        OnboardProviderResponse opened = world.azmanOpensKemasHome();

        Person azman = world.persons.findById(new PersonId(opened.personId())).orElseThrow();
        assertThat(azman.name()).isEqualTo("Azman");
        assertThat(azman.photo()).isEqualTo(new PhotoRef("photos/azman-1"));
        assertThat(azman.verifiedAt()).isEqualTo(CheckBuilder.NOW);
        assertThat(azman.identityNumber()).isEqualTo(new IdentityNumber("800101-14-1234"));
    }

    @Test
    @Tag("SETUP-1")
    void aForeignerCannotOpenAProviderAndNothingIsKept() {
        world.verification.finished("v-foreign", CheckBuilder.azman().residing(Residency.FOREIGNER).build());

        assertThatThrownBy(() -> world.onboarder.onboard(
                        new OnboardProviderRequest(GOOGLE, AZMAN, "Kemas Home", "v-foreign")))
                .isInstanceOf(ProviderRuleViolation.class);

        assertThat(world.providers.count()).isZero();
    }

    @Test
    @Tag("SETUP-1")
    void anProviderUnderEighteenCannotOpenAProvider() {
        LocalDate bornInMalaysiaOnTheDayAfterThisDateEighteenYearsAgo = LocalDate.of(2008, 12, 8);
        world.verification.finished(
                "v-young", CheckBuilder.azman().bornOn(bornInMalaysiaOnTheDayAfterThisDateEighteenYearsAgo).build());

        assertThatThrownBy(() -> world.onboarder.onboard(
                        new OnboardProviderRequest(GOOGLE, AZMAN, "Kemas Home", "v-young")))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("A person must be aged 18 or above");
    }

    @Test
    @Tag("SETUP-1")
    void theAgeIsCheckedAgainstTheDateInMalaysiaNotInUtc() {
        // 17:00 UTC on 7 December is 01:00 on 8 December in Malaysia: Azman's 18th birthday.
        Clock lateEveningInUtc = Clock.fixed(Instant.parse("2026-12-07T17:00:00Z"), ZoneOffset.UTC);
        ProviderWorld other = new ProviderWorld();
        PersonVerifier verifier = new PersonVerifier(other.verification, other.persons, lateEveningInUtc);
        other.verification.finished("v-birthday", CheckBuilder.azman().bornOn(LocalDate.of(2008, 12, 8)).build());

        assertThat(verifier.verify("v-birthday").name()).isEqualTo("Azman");
    }

    @Test
    @Tag("SETUP-9")
    void oneGoogleAccountCannotOpenTwoProviders() {
        world.azmanOpensKemasHome();
        world.verification.finished("v-second", CheckBuilder.siti().build());

        assertThatThrownBy(() -> world.onboarder.onboard(
                        new OnboardProviderRequest(GOOGLE, AZMAN, "Another Home", "v-second")))
                .isInstanceOf(ProviderAlreadyOpened.class)
                .hasMessage("This Google or Apple account already has a provider account");

        assertThat(world.providers.count()).isEqualTo(1);
        assertThat(world.persons.count()).isEqualTo(1);
    }

    @Test
    @Tag("SETUP-9")
    void theSameIdInAnotherSignInServiceIsAnotherAccount() {
        world.azmanOpensKemasHome();
        world.verification.finished("v-apple", CheckBuilder.siti().build());

        world.onboarder.onboard(new OnboardProviderRequest("APPLE", AZMAN, "Siti Home", "v-apple"));

        assertThat(world.providers.count()).isEqualTo(2);
    }

    @Test
    @Tag("SETUP-9")
    void anAccountFromAnUnknownSignInServiceIsRefused() {
        world.verification.finished("v-azman", CheckBuilder.azman().build());

        assertThatThrownBy(() -> world.onboarder.onboard(
                        new OnboardProviderRequest("FACEBOOK", AZMAN, "Kemas Home", "v-azman")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @Tag("SETUP-6")
    void aPersonHomaAlreadyKnowsIsRecognisedByTheNumberAndNotKeptTwice() {
        world.azmanOpensKemasHome();
        world.verification.finished("v-again", CheckBuilder.azman().named("Azman bin Ali").build());

        OnboardProviderResponse second =
                world.onboarder.onboard(new OnboardProviderRequest("APPLE", "apple-azman", "Azman Cleaning", "v-again"));

        assertThat(world.persons.count()).isEqualTo(1);
        assertThat(world.persons.findById(new PersonId(second.personId())).orElseThrow().name())
                .isEqualTo("Azman bin Ali");
    }

    @Test
    @Tag("SETUP-1")
    void aVerificationThatIsNotFinishedOpensNothing() {
        assertThatThrownBy(() -> world.onboarder.onboard(
                        new OnboardProviderRequest(GOOGLE, AZMAN, "Kemas Home", "v-unknown")))
                .isInstanceOf(IllegalStateException.class);

        assertThat(world.providers.count()).isZero();
    }

    @Test
    @Tag("SETUP-1")
    void aVerificationThatDidNotPassHasNoNumberAndOpensNothing() {
        world.verification.finished("v-failed", IdentityCheck.notPassed());

        assertThatThrownBy(() -> world.onboarder.onboard(
                        new OnboardProviderRequest(GOOGLE, AZMAN, "Kemas Home", "v-failed")))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The identity check did not pass");

        assertThat(world.providers.count()).isZero();
        assertThat(world.persons.count()).isZero();
    }
}
