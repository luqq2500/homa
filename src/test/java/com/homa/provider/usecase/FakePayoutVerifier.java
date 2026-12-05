package com.homa.provider.usecase;

import com.homa.provider.domain.AccountReference;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.usecase.port.out.PayoutAccountCheck;
import com.homa.provider.usecase.port.out.PayoutAccountVerifier;

/** The payment provider's account check: the account is the provider's unless the test says it is not. */
final class FakePayoutVerifier implements PayoutAccountVerifier {

    private boolean heldByProvider = true;
    private String lastToken;
    private String lastPersonName;
    private IdentityNumber lastPersonNumber;

    void accountIsInSomeoneElsesName() {
        heldByProvider = false;
    }

    String lastToken() {
        return lastToken;
    }

    String lastPersonName() {
        return lastPersonName;
    }

    IdentityNumber lastPersonNumber() {
        return lastPersonNumber;
    }

    @Override
    public PayoutAccountCheck check(String accountToken, String personName, IdentityNumber personNumber) {
        this.lastToken = accountToken;
        this.lastPersonName = personName;
        this.lastPersonNumber = personNumber;
        return new PayoutAccountCheck(new AccountReference("acct_" + accountToken), heldByProvider);
    }
}
