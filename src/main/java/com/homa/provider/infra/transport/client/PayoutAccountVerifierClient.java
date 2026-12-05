package com.homa.provider.infra.transport.client;

import com.homa.shared.gateway.GatewayHttp;
import com.homa.provider.domain.AccountReference;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.usecase.port.out.PayoutAccountCheck;
import com.homa.provider.usecase.port.out.PayoutAccountVerifier;

/**
 * Talks to the payment gateway, which fronts the payment provider.
 *
 * <pre>
 * POST /payout-accounts/check  {"accountToken": "...", "holderName": "...", "identityNumber": "..."}
 *   -> {"accountReference": "acct_...", "holderMatches": true}
 * </pre>
 *
 * The gateway checks that the account is held by the person with that name and number. It only reports the fact.
 */
public final class PayoutAccountVerifierClient implements PayoutAccountVerifier {

    record CheckRequest(String accountToken, String holderName, String identityNumber) {}

    record CheckResponse(String accountReference, boolean holderMatches) {}

    private final GatewayHttp gateway;

    public PayoutAccountVerifierClient(String baseUrl, String apiKey) {
        this.gateway = new GatewayHttp("payment gateway", baseUrl, apiKey);
    }

    @Override
    public PayoutAccountCheck check(String accountToken, String personName, IdentityNumber personNumber) {
        return gateway.post(
                "/payout-accounts/check",
                new CheckRequest(accountToken, personName, personNumber.digits()),
                CheckResponse.class,
                response -> new PayoutAccountCheck(new AccountReference(response.accountReference()), response.holderMatches()));
    }
}
