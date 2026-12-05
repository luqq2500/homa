package com.homa.provider.infra.transport.client;

import com.homa.shared.gateway.GatewayFailure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.AccountReference;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.usecase.port.out.PayoutAccountCheck;
import com.homa.testsupport.StubGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PayoutAccountVerifierClientTest {

    @Test
    @Tag("SETUP-2")
    @Tag("SETUP-6")
    void theProvidersNameAndNumberAreUsedToCheckWhoHoldsTheAccount() {
        try (StubGateway gateway = new StubGateway()
                .answers("/payout-accounts/check", 200, "{\"accountReference\": \"acct_maybank\", \"holderMatches\": true}")) {
            PayoutAccountVerifierClient client = new PayoutAccountVerifierClient(gateway.url(), "secret-key");

            PayoutAccountCheck check = client.check("tok_maybank", "Azman", new IdentityNumber("800101141234"));

            assertThat(check).isEqualTo(new PayoutAccountCheck(new AccountReference("acct_maybank"), true));
            assertThat(gateway.lastReceived().authorization()).isEqualTo("Bearer secret-key");
            assertThat(gateway.lastReceived().body())
                    .isEqualTo("{\"accountToken\":\"tok_maybank\",\"holderName\":\"Azman\",\"identityNumber\":\"800101141234\"}");
        }
    }

    @Test
    @Tag("SETUP-2")
    void anAccountHeldBySomeoneElseIsReportedAsNotTheProviders() {
        try (StubGateway gateway = new StubGateway()
                .answers("/payout-accounts/check", 200, "{\"accountReference\": \"acct_cimb\", \"holderMatches\": false}")) {
            PayoutAccountVerifierClient client = new PayoutAccountVerifierClient(gateway.url(), "k");

            assertThat(client.check("tok", "Azman", new IdentityNumber("800101141234")).heldByProvider()).isFalse();
        }
    }

    @Test
    void anAnswerWithoutAnAccountIsAGatewayFailure() {
        try (StubGateway gateway = new StubGateway().answers("/payout-accounts/check", 200, "{\"holderMatches\": true}")) {
            PayoutAccountVerifierClient client = new PayoutAccountVerifierClient(gateway.url(), "k");

            assertThatThrownBy(
                            () -> client.check("tok", "Azman", new IdentityNumber("800101141234")))
                    .isInstanceOf(GatewayFailure.class);
        }
    }
}
