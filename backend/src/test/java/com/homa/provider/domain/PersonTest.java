package com.homa.provider.domain;

import static com.homa.provider.domain.ProviderFixtures.TODAY;
import static com.homa.provider.domain.ProviderFixtures.identity;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.exception.RuleViolation;
import java.lang.reflect.RecordComponent;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PersonTest {

    private static void assertRefused(String rule, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo(rule));
    }

    @Test
    @Tag("PRV-1")
    void ownerMustBeMalaysianCitizenOrPermanentResident() {
        assertThat(Person.owner("p", identity("Azman", "1", LocalDate.of(1985, 3, 12), Residency.CITIZEN), TODAY).name()).isEqualTo("Azman");
        assertThat(Person.owner("p", identity("Azman", "1", LocalDate.of(1985, 3, 12), Residency.PERMANENT_RESIDENT), TODAY).id()).isEqualTo("p");
        assertRefused("PRV-1", () -> Person.owner("p", identity("Azman", "1", LocalDate.of(1985, 3, 12), Residency.FOREIGNER), TODAY));
    }

    @Test
    @Tag("PRV-1")
    void ownerMustBeAged18OrAbove() {
        LocalDate eighteenToday = TODAY.minusYears(18);

        assertThat(Person.owner("p", identity("A", "1", eighteenToday, Residency.CITIZEN), TODAY)).isNotNull();
        assertRefused("PRV-1", () -> Person.owner("p", identity("A", "1", eighteenToday.plusDays(1), Residency.CITIZEN), TODAY));
    }

    @Test
    @Tag("PRV-11")
    void helperMustBeAged18OrAbove() {
        LocalDate eighteenToday = TODAY.minusYears(18);

        assertThat(Person.helper("p", identity("S", "1", eighteenToday, Residency.CITIZEN), true, TODAY)).isNotNull();
        assertRefused("PRV-11", () -> Person.helper("p", identity("S", "1", eighteenToday.plusDays(1), Residency.CITIZEN), true, TODAY));
    }

    @Test
    @Tag("PRV-11")
    void helperMustBeVerifiedWithMyKadOrMyPr() {
        assertRefused("PRV-11", () -> Person.helper("p", identity("S", "1", LocalDate.of(1997, 1, 1), Residency.FOREIGNER), true, TODAY));
    }

    @Test
    @Tag("PRV-11")
    void helperCannotBecomeActiveWithoutOwnPrivacyConsent() {
        assertRefused("PRV-11", () -> Person.helper("p", ProviderFixtures.sitiIdentity(), false, TODAY));
        assertThat(ProviderFixtures.siti().privacyConsent()).isTrue();
        assertThat(ProviderFixtures.azman().privacyConsent()).isFalse();
    }

    @Test
    @Tag("PRV-3")
    void newFacePhotoReplacesOldOnlyOnceVerified() {
        Person siti = ProviderFixtures.siti();

        Person uploaded = siti.withPendingPhoto("new-face");
        assertThat(uploaded.photoId()).isEqualTo("face-siti");
        assertThat(uploaded.pendingPhotoId()).isEqualTo("new-face");

        Person verified = uploaded.photoVerified("new-face");
        assertThat(verified.photoId()).isEqualTo("new-face");
        assertThat(verified.pendingPhotoId()).isNull();
    }

    @Test
    @Tag("PRV-3")
    void theVerificationOfAnotherPhotoChangesNothing() {
        Person uploaded = ProviderFixtures.siti().withPendingPhoto("new-face");

        assertThat(uploaded.photoVerified("some-other-face")).isEqualTo(uploaded);
        assertThat(ProviderFixtures.siti().photoVerified("face-siti")).isEqualTo(ProviderFixtures.siti());
    }

    @Test
    @Tag("PRV-4")
    void holdsOnlyNamePhotoVerificationResultAndIdentityNumber() {
        // Homa holds Siti's name, photo, "passed, 4 December" and her MyKad number, but not a picture of her card.
        Set<String> held = Arrays.stream(Person.class.getRecordComponents()).map(RecordComponent::getName).collect(Collectors.toSet());

        assertThat(held).containsExactlyInAnyOrder("id", "name", "identityNumber", "verifiedOn", "photoId", "pendingPhotoId", "privacyConsent");

        Person siti = ProviderFixtures.siti();
        assertThat(siti.name()).isEqualTo("Siti");
        assertThat(siti.identityNumber()).isEqualTo("970101-14-1234");
        assertThat(siti.verifiedOn()).isEqualTo(TODAY.minusDays(2));
        assertThat(siti.photoId()).isEqualTo("face-siti");
    }
}
