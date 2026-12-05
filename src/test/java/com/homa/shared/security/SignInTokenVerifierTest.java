package com.homa.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.shared.security.SignInTokenVerifier.TrustedIssuer;
import com.homa.testsupport.TestSignIn;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("SETUP-9")
class SignInTokenVerifierTest {

    private static final String APPLE_CLIENT = "homa-apple-client";

    private final TestSignIn google = new TestSignIn();
    private final TestSignIn apple = new TestSignIn();
    private final SignInTokenVerifier verifier = new SignInTokenVerifier(List.of(
            new TrustedIssuer(
                    "GOOGLE", Set.of(TestSignIn.GOOGLE_ISSUER, "accounts.google.com"), TestSignIn.CLIENT, google.keys()),
            new TrustedIssuer("APPLE", Set.of(TestSignIn.APPLE_ISSUER), APPLE_CLIENT, apple.keys())));

    private static Instant inAnHour() {
        return Instant.now().plusSeconds(3600);
    }

    @Test
    void aGoogleTokenNamesTheGoogleAccountThatSignedIn() {
        VerifiedSignIn signIn = verifier.verify(google.google("google-azman"));

        assertThat(signIn).isEqualTo(new VerifiedSignIn("GOOGLE", "google-azman", null));
    }

    @Test
    void anAccountIsNamedByItsSignInProviderAndItsSubject() {
        assertThat(verifier.verify(google.google("1234")).accountKey()).isEqualTo("GOOGLE:1234");
        assertThat(new VerifiedSignIn("APPLE", "1234", null).accountKey()).isEqualTo("APPLE:1234");
    }

    @Test
    void anAppleTokenNamesTheAppleAccountThatSignedIn() {
        String token = apple.token(TestSignIn.APPLE_ISSUER, APPLE_CLIENT, "apple-azman", Map.of(), inAnHour());

        assertThat(verifier.verify(token)).isEqualTo(new VerifiedSignIn("APPLE", "apple-azman", null));
    }

    @Test
    void googleSometimesNamesItselfWithoutTheScheme() {
        String token = google.token("accounts.google.com", TestSignIn.CLIENT, "google-azman", Map.of(), inAnHour());

        assertThat(verifier.verify(token).provider()).isEqualTo("GOOGLE");
    }

    @Test
    void anEmailCountsOnlyWhenTheProviderVouchesForIt() {
        String vouched = google.googleWithEmail("google-nurul", "Nurul@homa.test");
        String notVouched = google.token(
                TestSignIn.GOOGLE_ISSUER,
                TestSignIn.CLIENT,
                "google-nurul",
                Map.of("email", "nurul@homa.test", "email_verified", false),
                inAnHour());
        String vouchedAsText = google.token(
                TestSignIn.GOOGLE_ISSUER,
                TestSignIn.CLIENT,
                "google-nurul",
                Map.of("email", "nurul@homa.test", "email_verified", "true"),
                inAnHour());

        assertThat(verifier.verify(vouched).verifiedEmail()).isEqualTo("Nurul@homa.test");
        assertThat(verifier.verify(notVouched).verifiedEmail()).isNull();
        assertThat(verifier.verify(vouchedAsText).verifiedEmail()).isEqualTo("nurul@homa.test");
    }

    @Test
    void aTokenThatHasExpiredIsRejected() {
        String expired = google.token(
                TestSignIn.GOOGLE_ISSUER, TestSignIn.CLIENT, "google-azman", Map.of(), Instant.now().minusSeconds(600));

        assertThatThrownBy(() -> verifier.verify(expired))
                .isInstanceOf(SignInRejected.class)
                .hasMessage("The sign-in token is not valid");
    }

    @Test
    void aTokenMadeForAnotherAppIsRejected() {
        String forAnotherApp =
                google.token(TestSignIn.GOOGLE_ISSUER, "someone-elses-client", "google-azman", Map.of(), inAnHour());

        assertThatThrownBy(() -> verifier.verify(forAnotherApp)).isInstanceOf(SignInRejected.class);
    }

    @Test
    void aTokenFromAnIssuerHomaDoesNotTrustIsRejected() {
        String stranger = google.token("https://evil.example", TestSignIn.CLIENT, "google-azman", Map.of(), inAnHour());

        assertThatThrownBy(() -> verifier.verify(stranger))
                .isInstanceOf(SignInRejected.class)
                .hasMessage("The sign-in token is not from Google or Apple");
    }

    @Test
    void aTokenSignedWithAnotherKeyIsRejected() {
        String forged = new TestSignIn().google("google-azman");

        assertThatThrownBy(() -> verifier.verify(forged)).isInstanceOf(SignInRejected.class);
    }

    @Test
    void aGoogleKeyCannotSignAnAppleToken() {
        String token = google.token(TestSignIn.APPLE_ISSUER, APPLE_CLIENT, "apple-azman", Map.of(), inAnHour());

        assertThatThrownBy(() -> verifier.verify(token)).isInstanceOf(SignInRejected.class);
    }

    @Test
    void aTokenWithoutASubjectIsRejected() {
        String nobody = google.token(TestSignIn.GOOGLE_ISSUER, TestSignIn.CLIENT, null, Map.of(), inAnHour());

        assertThatThrownBy(() -> verifier.verify(nobody)).isInstanceOf(SignInRejected.class);
    }

    @Test
    void aTokenThatIsNotSignedIsRejected() {
        String unsigned = new PlainJWT(new JWTClaimsSet.Builder()
                        .issuer(TestSignIn.GOOGLE_ISSUER)
                        .audience(TestSignIn.CLIENT)
                        .subject("google-azman")
                        .expirationTime(Date.from(inAnHour()))
                        .build())
                .serialize();

        assertThatThrownBy(() -> verifier.verify(unsigned)).isInstanceOf(SignInRejected.class);
    }

    @Test
    void somethingThatIsNotATokenIsRejected() {
        assertThatThrownBy(() -> verifier.verify("not-a-token")).isInstanceOf(SignInRejected.class);
    }

    @Test
    void noProviderIsTrustedUntilItIsConfigured() {
        SignInTokenVerifier nobodyTrusted = new SignInTokenVerifier(List.of());

        assertThatThrownBy(() -> nobodyTrusted.verify(google.google("google-azman")))
                .isInstanceOf(SignInRejected.class);
    }

    @Test
    void aBearerHeaderCarriesTheToken() {
        VerifiedSignIn signIn = verifier.verifyBearer("Bearer " + google.google("google-azman"));

        assertThat(signIn.accountKey()).isEqualTo("GOOGLE:google-azman");
    }

    @Test
    void theBearerWordCanBeInAnyLetterCaseAndTheTokenHasSpacesAroundIt() {
        String token = google.google("google-azman");

        assertThat(verifier.verifyBearer("bearer   " + token + "  ").subject()).isEqualTo("google-azman");
        assertThat(verifier.verifyBearer("BEARER " + token).subject()).isEqualTo("google-azman");
    }

    @Test
    void noHeaderOrAnotherKindOfHeaderMeansNobodySignedIn() {
        String token = google.google("google-azman");

        assertThatThrownBy(() -> verifier.verifyBearer(null))
                .isInstanceOf(SignInRejected.class)
                .hasMessage("Sign in with Google or Apple to continue");
        assertThatThrownBy(() -> verifier.verifyBearer("Basic " + token)).isInstanceOf(SignInRejected.class);
        assertThatThrownBy(() -> verifier.verifyBearer(token)).isInstanceOf(SignInRejected.class);
        assertThatThrownBy(() -> verifier.verifyBearer("Bearer ")).isInstanceOf(SignInRejected.class);
    }
}
