package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.IdentityNumber;

/** The payment provider's check that a bank account is held in the provider's own name (SETUP-2, SETUP-6). */
public interface PayoutAccountVerifier {

    PayoutAccountCheck check(String accountToken, String personName, IdentityNumber personNumber);
}
