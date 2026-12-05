package com.homa.chat.usecase;

import com.homa.chat.domain.CustomerId;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** The customers Chat knows, kept in memory. */
final class InMemoryCustomerDirectory implements CustomerDirectory {

    private final Map<String, CustomerId> byAccount = new HashMap<>();

    @Override
    public Optional<CustomerId> findByAccount(String account) {
        return Optional.ofNullable(byAccount.get(account));
    }

    @Override
    public void forget(CustomerId id) {
        byAccount.values().remove(id);
    }

    @Override
    public void save(CustomerId id, String account) {
        byAccount.put(account, id);
    }
}
