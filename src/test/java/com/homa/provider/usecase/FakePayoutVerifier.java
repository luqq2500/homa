package com.homa.provider.usecase;

import com.homa.provider.domain.AccountReference;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.usecase.port.out.PayoutAccountCheck;
import com.homa.provider.usecase.port.out.PayoutAccountVerifier;

/** The payment provider's account check: the account is the owner's unless the test says it is not. */
final class FakePayoutVerifier implements PayoutAccountVerifier {

    private boolean heldInOwnersName = true;
    private String lastToken;
    private String lastOwnerName;
    private IdentityNumber lastOwnerNumber;

    void accountIsInSomeoneElsesName() {
        heldInOwnersName = false;
    }

    String lastToken() {
        return lastToken;
    }

    String lastOwnerName() {
        return lastOwnerName;
    }

    IdentityNumber lastOwnerNumber() {
        return lastOwnerNumber;
    }

    @Override
    public PayoutAccountCheck check(String accountToken, String ownerName, IdentityNumber ownerNumber) {
        this.lastToken = accountToken;
        this.lastOwnerName = ownerName;
        this.lastOwnerNumber = ownerNumber;
        return new PayoutAccountCheck(new AccountReference("acct_" + accountToken), heldInOwnersName);
    }
}
