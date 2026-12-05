package com.homa.provider.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ValueTypesTest {

    @Test
    void generatedIdsAreDifferent() {
        assertThat(PersonId.generate()).isNotEqualTo(PersonId.generate());
        assertThat(ProviderId.generate()).isNotEqualTo(ProviderId.generate());
        assertThat(PersonId.generate().value()).isNotBlank();
    }

    @Test
    void idsAndKeysCannotBeBlank() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PersonId(" "))
                .withMessage("The person ID is required");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PersonId(null))
                .withMessage("The person ID is required");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ProviderId(""))
                .withMessage("The provider ID is required");
        assertThatIllegalArgumentException().isThrownBy(() -> new PhotoRef("")).withMessage("The photo key is required");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SupportAgent(" "))
                .withMessage("The Support agent ID is required");
    }

    @Test
    @Tag("SETUP-5")
    void aMyKadNumberHasTwelveDigitsWithOrWithoutDashes() {
        assertThat(new IdentityNumber("800101-14-1234").digits()).isEqualTo("800101141234");
        assertThat(new IdentityNumber("800101 14 1234")).isEqualTo(new IdentityNumber("800101141234"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new IdentityNumber("80010114123"))
                .withMessage("The MyKad or MyPR number must have 12 digits");
        assertThatIllegalArgumentException().isThrownBy(() -> new IdentityNumber("80010114123x"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new IdentityNumber(" "))
                .withMessage("The MyKad or MyPR number is required");
    }

    @Test
    @Tag("SETUP-6")
    void aMyKadNumberNeverPrintsItself() {
        IdentityNumber number = new IdentityNumber("800101-14-1234");

        assertThat(number.toString()).isEqualTo("IdentityNumber[hidden]").doesNotContain("8001");
    }

    @Test
    void aViewNeedsAnAgentAndATime() {
        SupportAgent agent = new SupportAgent("agent-1");

        assertThatNullPointerException().isThrownBy(() -> new IdentityNumberView(null, Instant.EPOCH)).withMessage("agent");
        assertThatNullPointerException().isThrownBy(() -> new IdentityNumberView(agent, null)).withMessage("at");
    }

    @Test
    void anIdentityCheckNeedsEveryFact() {
        CheckBuilder b = CheckBuilder.azman();
        IdentityNumber number = b.number();
        LocalDate born = b.dateOfBirth();
        PhotoRef photo = b.photo();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new IdentityCheck(true, " ", number, born, Residency.CITIZEN, photo, true, b.at()))
                .withMessage("The name is required");
        assertThatNullPointerException()
                .isThrownBy(() -> new IdentityCheck(true, "A", null, born, Residency.CITIZEN, photo, true, b.at()))
                .withMessage("number");
        assertThatNullPointerException()
                .isThrownBy(() -> new IdentityCheck(true, "A", number, null, Residency.CITIZEN, photo, true, b.at()))
                .withMessage("dateOfBirth");
        assertThatNullPointerException()
                .isThrownBy(() -> new IdentityCheck(true, "A", number, born, null, photo, true, b.at()))
                .withMessage("residency");
        assertThatNullPointerException()
                .isThrownBy(() -> new IdentityCheck(true, "A", number, born, Residency.CITIZEN, null, true, b.at()))
                .withMessage("facePhoto");
        assertThatNullPointerException()
                .isThrownBy(() -> new IdentityCheck(true, "A", number, born, Residency.CITIZEN, photo, true, null))
                .withMessage("checkedAt");
    }

    @Test
    void aCheckThatDidNotPassNeedsNoFacts() {
        IdentityCheck notPassed = IdentityCheck.notPassed();

        assertThat(notPassed.passed()).isFalse();
        assertThat(notPassed.name()).isNull();
        assertThat(notPassed.number()).isNull();
        assertThat(new IdentityCheck(false, null, null, null, null, null, false, null)).isEqualTo(notPassed);
    }

    @Test
    void aSignInSubjectIsNamedByItsProviderAndItsSubjectForOtherContexts() {
        assertThat(new SignInSubject(SignInProvider.GOOGLE, "1234").accountKey()).isEqualTo("GOOGLE:1234");
        assertThat(new SignInSubject(SignInProvider.APPLE, "1234").accountKey()).isEqualTo("APPLE:1234");
    }
}
