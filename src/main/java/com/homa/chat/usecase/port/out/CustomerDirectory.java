package com.homa.chat.usecase.port.out;

import com.homa.chat.domain.CustomerId;
import java.util.Optional;

/** The customers Customer has announced, with the account each signs in with, so Chat can tell who is who. */
public interface CustomerDirectory {

    Optional<CustomerId> findByAccount(String account);

    void save(CustomerId id, String account);

    /** Forgets a customer and the account they signed in with. */
    void forget(CustomerId id);
}
