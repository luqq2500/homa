package com.homa.payment.usecase.port.out;

import com.homa.payment.domain.PayoutAccount;
import com.homa.payment.domain.ProviderId;
import java.util.Optional;

public interface PayoutAccountRepository {

    Optional<PayoutAccount> find(ProviderId providerId);

    /** Stores the account a provider is paid to, in place of the one before. */
    void save(PayoutAccount account);
}
