package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.IdentityNumber;

/** The payment provider's check that a bank account is held in the owner's name (SETUP-2, SETUP-6). */
public interface PayoutAccountVerifier {

    PayoutAccountCheck check(String accountToken, String ownerName, IdentityNumber ownerNumber);
}
