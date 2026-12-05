package com.homa.provider.infra.transport.client;

import com.homa.shared.gateway.GatewayFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.IdentityCheck;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.PhotoRef;
import com.homa.provider.domain.Residency;
import java.time.Instant;
import java.time.LocalDate;
import com.homa.testsupport.StubGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class IdentityVerificationClientTest {

    private static final String SITI_RESULT = """
            {"passed": true, "name": "Siti", "identityNumber": "950310105678", "dateOfBirth": "1995-03-10",
             "residency": "PERMANENT_RESIDENT", "facePhotoKey": "photos/siti-1", "agreedToPrivacyNotice": true,
             "checkedAt": "2026-12-05T02:00:00Z", "extra": "ignored"}""";

    @Test
    @Tag("TEAM-1")
    void theFactsOfAFinishedVerificationBecomeAnIdentityCheck() {
        try (StubGateway gateway = new StubGateway().answers("/verifications/result", 200, SITI_RESULT)) {
            IdentityVerificationClient client = new IdentityVerificationClient(gateway.url(), "secret-key");

            IdentityCheck check = client.check("v-siti");

            assertThat(check)
                    .isEqualTo(new IdentityCheck(
                            true,
                            "Siti",
                            new IdentityNumber("950310105678"),
                            LocalDate.of(1995, 3, 10),
                            Residency.PERMANENT_RESIDENT,
                            new PhotoRef("photos/siti-1"),
                            true,
                            Instant.parse("2026-12-05T02:00:00Z")));
            assertThat(gateway.lastReceived().authorization()).isEqualTo("Bearer secret-key");
            assertThat(gateway.lastReceived().body()).isEqualTo("{\"verificationId\":\"v-siti\"}");
        }
    }

    @Test
    @Tag("SETUP-5")
    void verificationResultKeepsNoDocumentImages() {
        String withImages = SITI_RESULT.replace(
                "\"extra\": \"ignored\"",
                "\"documentFrontImage\": \"ZmFrZS1pbWFnZQ==\", \"documentBackImage\": \"ZmFrZS1pbWFnZQ==\"");
        try (StubGateway gateway = new StubGateway().answers("/verifications/result", 200, withImages)) {
            IdentityVerificationClient client = new IdentityVerificationClient(gateway.url(), "k");

            IdentityCheck check = client.check("v-siti");

            assertThat(check.toString()).doesNotContain("ZmFrZS1pbWFnZQ").doesNotContainIgnoringCase("image");
            assertThat(check.name()).isEqualTo("Siti");
            assertThat(check.facePhoto()).isEqualTo(new PhotoRef("photos/siti-1"));
        }
    }

    @Test
    @Tag("SETUP-1")
    void aVerificationThatDidNotPassComesBackWithNoFacts() {
        try (StubGateway gateway = new StubGateway().answers("/verifications/result", 200, "{\"passed\": false}")) {
            IdentityVerificationClient client = new IdentityVerificationClient(gateway.url(), "k");

            assertThat(client.check("v-failed")).isEqualTo(IdentityCheck.notPassed());
        }
    }

    @Test
    void aResultThatLeavesOutAgreementToThePrivacyNoticeCountsAsNotAgreed() {
        String result = SITI_RESULT.replace("\"agreedToPrivacyNotice\": true,", "");
        try (StubGateway gateway = new StubGateway().answers("/verifications/result", 200, result)) {
            IdentityVerificationClient client = new IdentityVerificationClient(gateway.url(), "k");

            assertThat(client.check("v-siti").agreedToPrivacyNotice()).isFalse();
        }
    }

    @Test
    void aResultHomaCannotReadIsAGatewayFailure() {
        for (String unreadable : new String[] {
            "this is not json",
            "{\"passed\": true}",
            SITI_RESULT.replace("PERMANENT_RESIDENT", "ALIEN"),
            SITI_RESULT.replace("1995-03-10", "10 March 1995"),
            SITI_RESULT.replace("950310105678", "12345")
        }) {
            try (StubGateway gateway = new StubGateway().answers("/verifications/result", 200, unreadable)) {
                IdentityVerificationClient client = new IdentityVerificationClient(gateway.url(), "k");

                assertThatThrownBy(() -> client.check("v-siti"))
                        .as(unreadable)
                        .isInstanceOf(GatewayFailure.class)
                        .hasMessageContaining("Homa cannot read");
            }
        }
    }

    @Test
    @Tag("SETUP-4")
    void theGatewayIsAskedWhetherTheFaceInANewPhotoIsTheSamePerson() {
        try (StubGateway gateway = new StubGateway()
                .answers("/verifications/face-match", 200, "{\"matches\": true}")) {
            IdentityVerificationClient client = new IdentityVerificationClient(gateway.url(), "secret-key");

            boolean matches = client.faceMatches(new IdentityNumber("950310105678"), new PhotoRef("photos/siti-2"));

            assertThat(matches).isTrue();
            assertThat(gateway.lastReceived().body())
                    .isEqualTo("{\"identityNumber\":\"950310105678\",\"photoKey\":\"photos/siti-2\"}");
        }
    }

    @Test
    @Tag("SETUP-4")
    void aFaceThatDoesNotMatchIsReportedAsNotMatching() {
        try (StubGateway gateway = new StubGateway()
                .answers("/verifications/face-match", 200, "{\"matches\": false}")) {
            IdentityVerificationClient client = new IdentityVerificationClient(gateway.url(), "k");

            assertThat(client.faceMatches(new IdentityNumber("950310105678"), new PhotoRef("p"))).isFalse();
        }
    }

    @Test
    void aFailureOfTheGatewayIsReportedAsOne() {
        try (StubGateway gateway = new StubGateway().answers("/verifications/result", 500, "{}")) {
            IdentityVerificationClient client = new IdentityVerificationClient(gateway.url(), "k");

            assertThatThrownBy(() -> client.check("v-siti"))
                    .isInstanceOf(GatewayFailure.class)
                    .hasMessage("The identity verification service answered 500 to /verifications/result");
        }
    }

    @Test
    void anUnreachableGatewayIsReportedAsAFailure() {
        IdentityVerificationClient client = new IdentityVerificationClient("http://127.0.0.1:1", "k");

        assertThatThrownBy(() -> client.check("v-siti"))
                .isInstanceOf(GatewayFailure.class)
                .hasMessageStartingWith("The identity verification service could not be reached");
    }

    @Test
    void aGatewayThatIsNotConfiguredFailsAtTheFirstCall() {
        assertThatThrownBy(() -> new IdentityVerificationClient("", "k").check("v-siti"))
                .isInstanceOf(GatewayFailure.class)
                .hasMessage("The identity verification service is not configured");
        assertThatThrownBy(() -> new IdentityVerificationClient(null, "k").check("v-siti"))
                .isInstanceOf(GatewayFailure.class);
    }
}
