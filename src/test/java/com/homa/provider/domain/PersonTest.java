package com.homa.provider.domain;

import static com.homa.provider.domain.CheckBuilder.NOW;
import static com.homa.provider.domain.CheckBuilder.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.exception.ProviderRuleViolation;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PersonTest {

    private final SupportAgent agent = new SupportAgent("agent-7");

    @Test
    @Tag("SETUP-1")
    @Tag("SETUP-5")
    void aVerifiedPersonKeepsTheirNamePhotoVerificationResultAndNumber() {
        PersonId id = PersonId.generate();

        Person azman = Person.verify(id, CheckBuilder.azman().build(), TODAY);

        assertThat(azman.id()).isEqualTo(id);
        assertThat(azman.name()).isEqualTo("Azman");
        assertThat(azman.photo()).isEqualTo(new PhotoRef("photos/azman-1"));
        assertThat(azman.pendingPhoto()).isEmpty();
        assertThat(azman.verifiedAt()).isEqualTo(NOW);
        assertThat(azman.identityNumber()).isEqualTo(new IdentityNumber("800101141234"));
        assertThat(azman.numberViews()).isEmpty();
    }

    @Test
    @Tag("SETUP-1")
    void aCheckThatDidNotPassVerifiesNobody() {
        assertThatThrownBy(() -> Person.verify(PersonId.generate(), CheckBuilder.azman().failed().build(), TODAY))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The identity check did not pass");
    }

    @Test
    @Tag("SETUP-1")
    void aCheckWithNoFactsAtAllVerifiesNobody() {
        assertThatThrownBy(() -> Person.verify(PersonId.generate(), IdentityCheck.notPassed(), TODAY))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The identity check did not pass");
    }

    @Test
    @Tag("SETUP-1")
    void providerMustBeACitizenOrPermanentResident() {
        assertThat(Person.verify(PersonId.generate(), CheckBuilder.azman().residing(Residency.CITIZEN).build(), TODAY))
                .isNotNull();
        assertThat(Person.verify(
                        PersonId.generate(),
                        CheckBuilder.azman().residing(Residency.PERMANENT_RESIDENT).build(),
                        TODAY))
                .isNotNull();
        assertThatThrownBy(() -> Person.verify(
                        PersonId.generate(), CheckBuilder.azman().residing(Residency.FOREIGNER).build(), TODAY))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("Only a Malaysian citizen or permanent resident can be verified with a MyKad or MyPR");
    }

    @Test
    @Tag("SETUP-1")
    @Tag("TEAM-1")
    void helperMustBeEighteenOrAbove() {
        CheckBuilder turnsEighteenToday = CheckBuilder.siti().bornOn(TODAY.minusYears(18));
        CheckBuilder turnsEighteenTomorrow = CheckBuilder.siti().bornOn(TODAY.minusYears(18).plusDays(1));

        assertThat(Person.verify(PersonId.generate(), turnsEighteenToday.build(), TODAY)).isNotNull();
        assertThatThrownBy(() -> Person.verify(PersonId.generate(), turnsEighteenTomorrow.build(), TODAY))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("A person must be aged 18 or above");
    }

    @Test
    @Tag("SETUP-1")
    void providerMustBeEighteenOrAbove() {
        CheckBuilder seventeen = CheckBuilder.azman().bornOn(TODAY.minusYears(17));

        assertThatThrownBy(() -> Person.verify(PersonId.generate(), seventeen.build(), TODAY))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("A person must be aged 18 or above");
    }

    @Test
    @Tag("TEAM-1")
    void helperCannotBeActivatedWithoutOwnConsent() {
        assertThatThrownBy(() -> Person.verify(
                        PersonId.generate(), CheckBuilder.siti().withoutAgreeingToThePrivacyNotice().build(), TODAY))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("A person must agree to Homa's privacy notice themselves");
    }

    @Test
    @Tag("TEAM-1")
    void theConsentIsRecordedWhenThePersonAgreesDuringTheCheck() {
        assertThat(CheckBuilder.siti().verifiedPerson().privacyNoticeAgreedAt()).isEqualTo(NOW);
    }

    @Test
    @Tag("SETUP-4")
    void aNewPhotoWaitsAndTheOldPhotoStaysUntilItIsVerified() {
        Person azman = CheckBuilder.azman().verifiedPerson();

        azman.proposePhoto(new PhotoRef("photos/azman-2"));

        assertThat(azman.photo()).isEqualTo(new PhotoRef("photos/azman-1"));
        assertThat(azman.pendingPhoto()).contains(new PhotoRef("photos/azman-2"));
    }

    @Test
    @Tag("SETUP-4")
    void newPhotoReplacesTheOldOneOnlyOnceVerified() {
        Person azman = CheckBuilder.azman().verifiedPerson();
        azman.proposePhoto(new PhotoRef("photos/azman-2"));
        assertThat(azman.photo()).isEqualTo(new PhotoRef("photos/azman-1"));

        azman.approvePendingPhoto();

        assertThat(azman.photo()).isEqualTo(new PhotoRef("photos/azman-2"));
        assertThat(azman.pendingPhoto()).isEmpty();
    }

    @Test
    @Tag("SETUP-4")
    void aRejectedNewPhotoLeavesTheOldOneInUse() {
        Person azman = CheckBuilder.azman().verifiedPerson();
        azman.proposePhoto(new PhotoRef("photos/azman-2"));

        azman.rejectPendingPhoto();

        assertThat(azman.photo()).isEqualTo(new PhotoRef("photos/azman-1"));
        assertThat(azman.pendingPhoto()).isEmpty();
    }

    @Test
    @Tag("SETUP-4")
    void aLaterPhotoTakesThePlaceOfOneStillWaiting() {
        Person azman = CheckBuilder.azman().verifiedPerson();
        azman.proposePhoto(new PhotoRef("photos/azman-2"));

        azman.proposePhoto(new PhotoRef("photos/azman-3"));

        assertThat(azman.pendingPhoto()).contains(new PhotoRef("photos/azman-3"));
    }

    @Test
    @Tag("SETUP-4")
    void withNoNewPhotoWaitingThereIsNothingToApproveOrReject() {
        Person azman = CheckBuilder.azman().verifiedPerson();

        assertThatThrownBy(azman::approvePendingPhoto)
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("There is no new photo waiting to be verified");
        assertThatThrownBy(azman::rejectPendingPhoto)
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("There is no new photo waiting to be verified");
    }

    @Test
    @Tag("SETUP-4")
    void aNewPhotoCannotBeMissing() {
        Person azman = CheckBuilder.azman().verifiedPerson();

        assertThatNullPointerException().isThrownBy(() -> azman.proposePhoto(null)).withMessage("newPhoto");
    }

    @Test
    @Tag("SETUP-6")
    void revealingAnIdentityNumberRecordsTheView() {
        Person siti = CheckBuilder.siti().verifiedPerson();
        Instant at = Instant.parse("2026-12-06T03:00:00Z");

        IdentityNumber number = siti.revealNumberTo(agent, at);

        assertThat(number).isEqualTo(new IdentityNumber("950310105678"));
        assertThat(siti.numberViews()).containsExactly(new IdentityNumberView(agent, at));
    }

    @Test
    @Tag("SETUP-6")
    void everyViewIsRecordedInOrder() {
        Person siti = CheckBuilder.siti().verifiedPerson();
        Instant first = Instant.parse("2026-12-06T03:00:00Z");
        Instant second = Instant.parse("2026-12-07T03:00:00Z");

        siti.revealNumberTo(agent, first);
        siti.revealNumberTo(new SupportAgent("agent-9"), second);

        assertThat(siti.numberViews())
                .containsExactly(
                        new IdentityNumberView(agent, first),
                        new IdentityNumberView(new SupportAgent("agent-9"), second));
    }

    @Test
    @Tag("SETUP-6")
    void theRecordOfViewsCannotBeChangedFromOutside() {
        Person siti = CheckBuilder.siti().verifiedPerson();
        siti.revealNumberTo(agent, NOW);

        assertThatThrownBy(() -> siti.numberViews().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(siti.numberViews()).hasSize(1);
    }

    @Test
    @Tag("TEAM-4")
    void removedHelperReturnsOnlyThroughNewVerification() {
        Person nurul = CheckBuilder.siti().named("Nurul").verifiedPerson();
        nurul.proposePhoto(new PhotoRef("photos/nurul-old-pending"));
        nurul.revealNumberTo(agent, NOW);
        Instant later = Instant.parse("2027-03-01T02:00:00Z");
        IdentityCheck again = new IdentityCheck(
                true,
                "Nurul Huda",
                new IdentityNumber("950310-10-5678"),
                LocalDate.of(1995, 3, 10),
                Residency.PERMANENT_RESIDENT,
                new PhotoRef("photos/nurul-new"),
                true,
                later);

        nurul.verifyAgain(again, TODAY.plusMonths(3));

        assertThat(nurul.name()).isEqualTo("Nurul Huda");
        assertThat(nurul.photo()).isEqualTo(new PhotoRef("photos/nurul-new"));
        assertThat(nurul.pendingPhoto()).isEmpty();
        assertThat(nurul.verifiedAt()).isEqualTo(later);
        assertThat(nurul.privacyNoticeAgreedAt()).isEqualTo(later);
        assertThat(nurul.numberViews()).hasSize(1);
    }

    @Test
    @Tag("TEAM-4")
    void aCheckForAnotherNumberDoesNotVerifyThePersonAgain() {
        Person siti = CheckBuilder.siti().verifiedPerson();

        assertThatThrownBy(() -> siti.verifyAgain(CheckBuilder.azman().build(), TODAY))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The check is for a different MyKad or MyPR number");
        assertThat(siti.name()).isEqualTo("Siti");
    }

    @Test
    @Tag("TEAM-4")
    void aCheckThatFailsDoesNotVerifyThePersonAgainEither() {
        Person siti = CheckBuilder.siti().verifiedPerson();

        assertThatThrownBy(() -> siti.verifyAgain(CheckBuilder.siti().failed().build(), TODAY))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The identity check did not pass");
    }

    @Test
    void aStoredPersonComesBackAsItWas() {
        PersonId id = PersonId.generate();
        IdentityNumberView view = new IdentityNumberView(agent, NOW);

        Person person = Person.restore(
                id,
                "Nurul",
                new IdentityNumber("990909-10-1111"),
                NOW,
                NOW.plusSeconds(5),
                new PhotoRef("photos/nurul-1"),
                new PhotoRef("photos/nurul-2"),
                List.of(view),
                NOW.plusSeconds(9),
                NOW.plusSeconds(99));

        assertThat(person.id()).isEqualTo(id);
        assertThat(person.name()).isEqualTo("Nurul");
        assertThat(person.identityNumber()).isEqualTo(new IdentityNumber("990909101111"));
        assertThat(person.verifiedAt()).isEqualTo(NOW);
        assertThat(person.privacyNoticeAgreedAt()).isEqualTo(NOW.plusSeconds(5));
        assertThat(person.photo()).isEqualTo(new PhotoRef("photos/nurul-1"));
        assertThat(person.pendingPhoto()).contains(new PhotoRef("photos/nurul-2"));
        assertThat(person.numberViews()).containsExactly(view);
    }

    @Test
    void aStoredPersonNeedsEverything() {
        IdentityNumber number = new IdentityNumber("990909-10-1111");
        PhotoRef photo = new PhotoRef("p");
        PersonId id = PersonId.generate();

        assertThatNullPointerException()
                .isThrownBy(() -> Person.restore(null, "N", number, NOW, NOW, photo, null, List.of(), null, null))
                .withMessage("id");
        for (String missing : new String[] {null, "", " "}) {
            assertThatThrownBy(() -> Person.restore(id, missing, number, NOW, NOW, photo, null, List.of(), null, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("The name is required");
        }
        assertThatNullPointerException()
                .isThrownBy(() -> Person.restore(id, "N", null, NOW, NOW, photo, null, List.of(), null, null))
                .withMessage("identityNumber");
        assertThatNullPointerException()
                .isThrownBy(() -> Person.restore(id, "N", number, null, NOW, photo, null, List.of(), null, null))
                .withMessage("verifiedAt");
        assertThatNullPointerException()
                .isThrownBy(() -> Person.restore(id, "N", number, NOW, null, photo, null, List.of(), null, null))
                .withMessage("privacyNoticeAgreedAt");
        assertThatNullPointerException()
                .isThrownBy(() -> Person.restore(id, "N", number, NOW, NOW, null, null, List.of(), null, null))
                .withMessage("photo");
    }

    // Retention

    private static final Instant LEFT = Instant.parse("2026-12-07T12:00:00Z");
    private static final Instant TWELVE_MONTHS_AFTER_LEAVING = Instant.parse("2027-12-07T12:00:00Z");

    private Person aPersonWhoLeft() {
        Person person = Person.verify(PersonId.generate(), CheckBuilder.siti().build(), TODAY);
        person.leaves(LEFT);
        return person;
    }

    @Test
    void aPersonWhoLeftKeepsTheirIdentityDataForTwelveMonths() {
        Person person = aPersonWhoLeft();

        assertThat(person.purge(TWELVE_MONTHS_AFTER_LEAVING.minusSeconds(1))).isFalse();

        assertThat(person.isPurged()).isFalse();
        assertThat(person.name()).isEqualTo("Siti");
        assertThat(person.leftAt()).contains(LEFT);
    }

    @Test
    void aPersonWhoLeftLosesTheirNameNumberAndPhotosAfterTwelveMonths() {
        Person person = aPersonWhoLeft();
        person.proposePhoto(new PhotoRef("photos/new"));

        assertThat(person.purge(TWELVE_MONTHS_AFTER_LEAVING)).isTrue();

        assertThat(person.isPurged()).isTrue();
        assertThat(person.purgedAt()).contains(TWELVE_MONTHS_AFTER_LEAVING);
        assertThat(person.name()).isEqualTo(Person.REMOVED);
        assertThat(person.identityNumber()).isEqualTo(IdentityNumber.REMOVED);
        assertThat(person.photo()).isEqualTo(new PhotoRef(Person.REMOVED));
        assertThat(person.pendingPhoto()).isEmpty();
        assertThat(person.purge(TWELVE_MONTHS_AFTER_LEAVING.plusSeconds(1))).isFalse();
    }

    @Test
    void aPersonWhoNeverLeftIsNeverPurged() {
        Person person = Person.verify(PersonId.generate(), CheckBuilder.siti().build(), TODAY);

        assertThat(person.purge(TWELVE_MONTHS_AFTER_LEAVING.plusSeconds(86_400L * 3650))).isFalse();
        assertThat(person.leftAt()).isEmpty();
    }

    @Test
    void theTimeStartsWhenThePersonFirstLeftAndNotWhenTheyAreToldAgain() {
        Person person = aPersonWhoLeft();

        person.leaves(LEFT.plusSeconds(86_400));

        assertThat(person.leftAt()).contains(LEFT);
    }

    @Test
    void aPersonVerifiedAgainHasNotLeft() {
        Person person = aPersonWhoLeft();

        person.verifyAgain(CheckBuilder.siti().build(), TODAY);

        assertThat(person.leftAt()).isEmpty();
        assertThat(person.purge(TWELVE_MONTHS_AFTER_LEAVING.plusSeconds(86_400L * 3650))).isFalse();
    }

    @Test
    void aPurgedPersonsNumberCannotBeOpened() {
        Person person = aPersonWhoLeft();
        person.purge(TWELVE_MONTHS_AFTER_LEAVING);

        assertThatThrownBy(() -> person.revealNumberTo(agent, TWELVE_MONTHS_AFTER_LEAVING))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("This person's identity data was removed");
        assertThat(person.numberViews()).isEmpty();
    }
}
